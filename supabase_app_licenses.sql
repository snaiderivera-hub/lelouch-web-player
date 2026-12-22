-- ============================================================================
-- LELOUCH PLAYER — SISTEMA DE LICENCIAS Y CONTROL DE DISPOSITIVOS (100% SUPABASE)
-- Ejecutar en Supabase -> SQL Editor -> New Query -> Run
-- ============================================================================

-- 1. Tabla principal de licencias / códigos de acceso
CREATE TABLE IF NOT EXISTS public.app_licenses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code TEXT NOT NULL UNIQUE,
    user_name TEXT NOT NULL DEFAULT 'Usuario',
    max_devices INTEGER NOT NULL DEFAULT 1 CHECK (max_devices >= 1 AND max_devices <= 50),
    expires_at TIMESTAMPTZ NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Normalizar siempre el código a MAYÚSCULAS sin espacios
CREATE OR REPLACE FUNCTION public.normalize_license_code()
RETURNS TRIGGER AS $$
BEGIN
    NEW.code := UPPER(TRIM(NEW.code));
    NEW.updated_at := NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_normalize_license_code ON public.app_licenses;
CREATE TRIGGER trg_normalize_license_code
    BEFORE INSERT OR UPDATE ON public.app_licenses
    FOR EACH ROW EXECUTE FUNCTION public.normalize_license_code();

-- 2. Tabla de dispositivos vinculados por licencia (ANDROID_ID único)
CREATE TABLE IF NOT EXISTS public.app_license_devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    license_id UUID NOT NULL REFERENCES public.app_licenses(id) ON DELETE CASCADE,
    device_id TEXT NOT NULL,
    device_model TEXT NOT NULL DEFAULT 'Android',
    registered_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (license_id, device_id)
);

CREATE INDEX IF NOT EXISTS idx_app_license_devices_license_id
    ON public.app_license_devices(license_id);

-- 3. Función RPC atómica para validar/activar código desde la APK Standalone
CREATE OR REPLACE FUNCTION public.verify_app_license(
    p_code TEXT,
    p_device_id TEXT,
    p_device_model TEXT DEFAULT 'Android'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    v_clean_code TEXT := UPPER(TRIM(COALESCE(p_code, '')));
    v_clean_device TEXT := TRIM(COALESCE(p_device_id, ''));
    v_clean_model TEXT := LEFT(TRIM(COALESCE(p_device_model, 'Android')), 80);
    v_lic public.app_licenses%ROWTYPE;
    v_device_exists BOOLEAN := FALSE;
    v_used_count INTEGER := 0;
BEGIN
    IF v_clean_code = '' OR v_clean_device = '' THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'reason', 'INVALID_INPUT',
            'message', 'Ingresa un código de acceso válido.'
        );
    END IF;

    -- Bloqueo de fila para evitar condiciones de carrera si dos dispositivos activan a la vez
    SELECT * INTO v_lic
    FROM public.app_licenses
    WHERE code = v_clean_code
    FOR UPDATE;

    IF NOT FOUND THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'reason', 'NOT_FOUND',
            'message', 'Código de acceso no válido.'
        );
    END IF;

    IF NOT v_lic.is_active THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'reason', 'INACTIVE',
            'message', 'Este código fue desactivado por el administrador.',
            'user_name', v_lic.user_name
        );
    END IF;

    IF v_lic.expires_at IS NOT NULL AND v_lic.expires_at <= NOW() THEN
        RETURN jsonb_build_object(
            'valid', FALSE,
            'reason', 'EXPIRED',
            'message', 'Tu licencia ha vencido. Contacta al administrador para renovarla.',
            'user_name', v_lic.user_name,
            'expires_at', v_lic.expires_at
        );
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM public.app_license_devices
        WHERE license_id = v_lic.id AND device_id = v_clean_device
    ) INTO v_device_exists;

    SELECT COUNT(*)::INTEGER INTO v_used_count
    FROM public.app_license_devices
    WHERE license_id = v_lic.id;

    IF v_device_exists THEN
        UPDATE public.app_license_devices
        SET last_seen_at = NOW(), device_model = v_clean_model
        WHERE license_id = v_lic.id AND device_id = v_clean_device;
    ELSE
        IF v_used_count >= v_lic.max_devices THEN
            RETURN jsonb_build_object(
                'valid', FALSE,
                'reason', 'DEVICE_LIMIT',
                'message', FORMAT('Límite de dispositivos alcanzado (%s/%s). Pide al administrador liberar un equipo.', v_used_count, v_lic.max_devices),
                'user_name', v_lic.user_name,
                'devices_used', v_used_count,
                'max_devices', v_lic.max_devices
            );
        END IF;

        INSERT INTO public.app_license_devices (license_id, device_id, device_model)
        VALUES (v_lic.id, v_clean_device, v_clean_model);
        v_used_count := v_used_count + 1;
    END IF;

    RETURN jsonb_build_object(
        'valid', TRUE,
        'reason', 'OK',
        'message', 'Acceso autorizado.',
        'user_name', v_lic.user_name,
        'code', v_lic.code,
        'expires_at', v_lic.expires_at,
        'devices_used', v_used_count,
        'max_devices', v_lic.max_devices
    );
END;
$$;

-- Permitir ejecución del RPC desde la app (rol anon y authenticated)
GRANT EXECUTE ON FUNCTION public.verify_app_license(TEXT, TEXT, TEXT) TO anon, authenticated;

-- Políticas para que tu APK personal (Ajustes -> Licencias) pueda administrar CRUD completo
ALTER TABLE public.app_licenses ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.app_license_devices ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "allow_all_app_licenses" ON public.app_licenses;
CREATE POLICY "allow_all_app_licenses" ON public.app_licenses
    FOR ALL TO anon, authenticated USING (TRUE) WITH CHECK (TRUE);

DROP POLICY IF EXISTS "allow_all_app_license_devices" ON public.app_license_devices;
CREATE POLICY "allow_all_app_license_devices" ON public.app_license_devices
    FOR ALL TO anon, authenticated USING (TRUE) WITH CHECK (TRUE);
