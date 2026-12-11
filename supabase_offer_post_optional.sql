-- Ejecutar una sola vez en Supabase SQL Editor para permitir cotizaciones
-- directas a un prestador, sin asociarlas a una publicación.
ALTER TABLE public.offers
    ALTER COLUMN post_id DROP NOT NULL;
