-- ============================================================================
-- CamellAndo - Políticas RLS y permisos para feed público y lectura de perfiles
-- Ejecutar en Supabase Dashboard -> SQL Editor
-- ============================================================================

-- 1. PROFILES: permitir lectura pública de perfiles (nombre, profesión, ubicación)
--    para que publicaciones, comentarios y reacciones muestren el nombre real.
GRANT USAGE ON SCHEMA public TO anon, authenticated;
GRANT SELECT ON public.profiles TO anon, authenticated;
GRANT INSERT, UPDATE ON public.profiles TO authenticated;

ALTER TABLE public.profiles ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public profiles are viewable by everyone" ON public.profiles;
DROP POLICY IF EXISTS "Users can view own profile" ON public.profiles;
DROP POLICY IF EXISTS "Users can insert own profile" ON public.profiles;
DROP POLICY IF EXISTS "Users can update own profile" ON public.profiles;

CREATE POLICY "Public profiles are viewable by everyone"
ON public.profiles
FOR SELECT
TO anon, authenticated
USING (true);

CREATE POLICY "Users can insert own profile"
ON public.profiles
FOR INSERT
TO authenticated
WITH CHECK (auth.uid() = id);

CREATE POLICY "Users can update own profile"
ON public.profiles
FOR UPDATE
TO authenticated
USING (auth.uid() = id)
WITH CHECK (auth.uid() = id);

-- 2. SERVICE_POSTS: permitir que todos los usuarios vean todas las publicaciones públicas
GRANT SELECT ON public.service_posts TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON public.service_posts TO authenticated;

ALTER TABLE public.service_posts ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public service posts are viewable by everyone" ON public.service_posts;
DROP POLICY IF EXISTS "Users can view own service posts" ON public.service_posts;
DROP POLICY IF EXISTS "Providers can insert own service posts" ON public.service_posts;
DROP POLICY IF EXISTS "Providers can update own service posts" ON public.service_posts;
DROP POLICY IF EXISTS "Providers can delete own service posts" ON public.service_posts;

CREATE POLICY "Public service posts are viewable by everyone"
ON public.service_posts
FOR SELECT
TO anon, authenticated
USING (status = 'OPEN' OR auth.uid() = provider_id);

CREATE POLICY "Providers can insert own service posts"
ON public.service_posts
FOR INSERT
TO authenticated
WITH CHECK (auth.uid() = provider_id);

CREATE POLICY "Providers can update own service posts"
ON public.service_posts
FOR UPDATE
TO authenticated
USING (auth.uid() = provider_id)
WITH CHECK (auth.uid() = provider_id);

CREATE POLICY "Providers can delete own service posts"
ON public.service_posts
FOR DELETE
TO authenticated
USING (auth.uid() = provider_id);

-- 3. POST_IMAGES: lectura pública y escritura por el autor del post
GRANT SELECT ON public.post_images TO anon, authenticated;
GRANT INSERT, DELETE ON public.post_images TO authenticated;

ALTER TABLE public.post_images ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Post images are viewable by everyone" ON public.post_images;
DROP POLICY IF EXISTS "Post owners can manage post images" ON public.post_images;

CREATE POLICY "Post images are viewable by everyone"
ON public.post_images
FOR SELECT
TO anon, authenticated
USING (true);

CREATE POLICY "Post owners can manage post images"
ON public.post_images
FOR ALL
TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.service_posts p
        WHERE p.id = post_images.post_id AND p.provider_id = auth.uid()
    )
)
WITH CHECK (
    EXISTS (
        SELECT 1 FROM public.service_posts p
        WHERE p.id = post_images.post_id AND p.provider_id = auth.uid()
    )
);

-- 4. POST_LIKES, POST_COMMENTS, COMMENT_LIKES: lectura pública y acciones autenticadas
GRANT SELECT ON public.post_likes, public.post_comments, public.comment_likes TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON public.post_likes, public.post_comments, public.comment_likes TO authenticated;

ALTER TABLE public.post_likes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.post_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.comment_likes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Post likes viewable by everyone" ON public.post_likes;
DROP POLICY IF EXISTS "Users can manage own post likes" ON public.post_likes;
CREATE POLICY "Post likes viewable by everyone" ON public.post_likes FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "Users can manage own post likes" ON public.post_likes FOR ALL TO authenticated
USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

DROP POLICY IF EXISTS "Post comments viewable by everyone" ON public.post_comments;
DROP POLICY IF EXISTS "Users can insert own post comments" ON public.post_comments;
DROP POLICY IF EXISTS "Users can update own post comments" ON public.post_comments;
DROP POLICY IF EXISTS "Users can delete own post comments" ON public.post_comments;
CREATE POLICY "Post comments viewable by everyone" ON public.post_comments FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "Users can insert own post comments" ON public.post_comments FOR INSERT TO authenticated WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Users can update own post comments" ON public.post_comments FOR UPDATE TO authenticated USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);
CREATE POLICY "Users can delete own post comments" ON public.post_comments FOR DELETE TO authenticated USING (auth.uid() = user_id);

DROP POLICY IF EXISTS "Comment likes viewable by everyone" ON public.comment_likes;
DROP POLICY IF EXISTS "Users can manage own comment likes" ON public.comment_likes;
CREATE POLICY "Comment likes viewable by everyone" ON public.comment_likes FOR SELECT TO anon, authenticated USING (true);
CREATE POLICY "Users can manage own comment likes" ON public.comment_likes FOR ALL TO authenticated
USING (auth.uid() = user_id) WITH CHECK (auth.uid() = user_id);

-- 5. PORTFOLIOS: lectura para usuarios autenticados y escritura por el proveedor dueño
GRANT SELECT ON public.portfolios, public.portfolio_items, public.portfolio_item_images TO authenticated;
GRANT INSERT, UPDATE, DELETE ON public.portfolios, public.portfolio_items, public.portfolio_item_images TO authenticated;

ALTER TABLE public.portfolios ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.portfolio_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.portfolio_item_images ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Authenticated users can view portfolios" ON public.portfolios;
DROP POLICY IF EXISTS "Providers can insert own portfolios" ON public.portfolios;
DROP POLICY IF EXISTS "Providers can update own portfolios" ON public.portfolios;
DROP POLICY IF EXISTS "Providers can delete own portfolios" ON public.portfolios;

CREATE POLICY "Authenticated users can view portfolios"
ON public.portfolios FOR SELECT TO authenticated
USING (true);

CREATE POLICY "Providers can insert own portfolios"
ON public.portfolios FOR INSERT TO authenticated
WITH CHECK (auth.uid() = provider_id);

CREATE POLICY "Providers can update own portfolios"
ON public.portfolios FOR UPDATE TO authenticated
USING (auth.uid() = provider_id)
WITH CHECK (auth.uid() = provider_id);

CREATE POLICY "Providers can delete own portfolios"
ON public.portfolios FOR DELETE TO authenticated
USING (auth.uid() = provider_id);

DROP POLICY IF EXISTS "Authenticated users can view portfolio items" ON public.portfolio_items;
DROP POLICY IF EXISTS "Providers can insert own portfolio items" ON public.portfolio_items;
DROP POLICY IF EXISTS "Providers can update own portfolio items" ON public.portfolio_items;
DROP POLICY IF EXISTS "Providers can delete own portfolio items" ON public.portfolio_items;

CREATE POLICY "Authenticated users can view portfolio items"
ON public.portfolio_items FOR SELECT TO authenticated
USING (true);

CREATE POLICY "Providers can insert own portfolio items"
ON public.portfolio_items FOR INSERT TO authenticated
WITH CHECK (
    EXISTS (
        SELECT 1 FROM public.portfolios p
        WHERE p.id = portfolio_items.portfolio_id
          AND p.provider_id = auth.uid()
    )
);

CREATE POLICY "Providers can update own portfolio items"
ON public.portfolio_items FOR UPDATE TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.portfolios p
        WHERE p.id = portfolio_items.portfolio_id
          AND p.provider_id = auth.uid()
    )
)
WITH CHECK (
    EXISTS (
        SELECT 1 FROM public.portfolios p
        WHERE p.id = portfolio_items.portfolio_id
          AND p.provider_id = auth.uid()
    )
);

CREATE POLICY "Providers can delete own portfolio items"
ON public.portfolio_items FOR DELETE TO authenticated
USING (
    EXISTS (
        SELECT 1 FROM public.portfolios p
        WHERE p.id = portfolio_items.portfolio_id
          AND p.provider_id = auth.uid()
    )
);

DROP POLICY IF EXISTS "Authenticated users can view portfolio item images" ON public.portfolio_item_images;
DROP POLICY IF EXISTS "Providers can insert own portfolio item images" ON public.portfolio_item_images;
DROP POLICY IF EXISTS "Providers can update own portfolio item images" ON public.portfolio_item_images;
DROP POLICY IF EXISTS "Providers can delete own portfolio item images" ON public.portfolio_item_images;

CREATE POLICY "Authenticated users can view portfolio item images"
ON public.portfolio_item_images FOR SELECT TO authenticated
USING (true);

CREATE POLICY "Providers can insert own portfolio item images"
ON public.portfolio_item_images FOR INSERT TO authenticated
WITH CHECK (
    EXISTS (
        SELECT 1
        FROM public.portfolio_items pi
        JOIN public.portfolios p ON p.id = pi.portfolio_id
        WHERE pi.id = portfolio_item_images.portfolio_item_id
          AND p.provider_id = auth.uid()
    )
);

CREATE POLICY "Providers can update own portfolio item images"
ON public.portfolio_item_images FOR UPDATE TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.portfolio_items pi
        JOIN public.portfolios p ON p.id = pi.portfolio_id
        WHERE pi.id = portfolio_item_images.portfolio_item_id
          AND p.provider_id = auth.uid()
    )
)
WITH CHECK (
    EXISTS (
        SELECT 1
        FROM public.portfolio_items pi
        JOIN public.portfolios p ON p.id = pi.portfolio_id
        WHERE pi.id = portfolio_item_images.portfolio_item_id
          AND p.provider_id = auth.uid()
    )
);

CREATE POLICY "Providers can delete own portfolio item images"
ON public.portfolio_item_images FOR DELETE TO authenticated
USING (
    EXISTS (
        SELECT 1
        FROM public.portfolio_items pi
        JOIN public.portfolios p ON p.id = pi.portfolio_id
        WHERE pi.id = portfolio_item_images.portfolio_item_id
          AND p.provider_id = auth.uid()
    )
);

-- 6. STORAGE (camellando-images): lectura pública y subida autenticada
DROP POLICY IF EXISTS "Public read camellando-images" ON storage.objects;
DROP POLICY IF EXISTS "Authenticated upload camellando-images" ON storage.objects;
DROP POLICY IF EXISTS "Authenticated delete camellando-images" ON storage.objects;

CREATE POLICY "Public read camellando-images"
ON storage.objects FOR SELECT
TO anon, authenticated
USING (bucket_id = 'camellando-images');

CREATE POLICY "Authenticated upload camellando-images"
ON storage.objects FOR INSERT
TO authenticated
WITH CHECK (bucket_id = 'camellando-images');

CREATE POLICY "Authenticated delete camellando-images"
ON storage.objects FOR DELETE
TO authenticated
USING (bucket_id = 'camellando-images');

-- 7. OFFERS: negociación entre cliente y prestador
GRANT SELECT, INSERT, UPDATE ON public.offers TO authenticated;
ALTER TABLE public.offers ENABLE ROW LEVEL SECURITY;

DO $$
DECLARE pol record;
BEGIN
    FOR pol IN
        SELECT policyname
        FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'offers'
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON public.offers', pol.policyname);
    END LOOP;
END $$;

CREATE POLICY "Offer participants can view offers"
ON public.offers FOR SELECT TO authenticated
USING (auth.uid() = client_id OR auth.uid() = provider_id);

CREATE POLICY "Authenticated users can create offers"
ON public.offers FOR INSERT TO authenticated
WITH CHECK (auth.uid() = client_id OR auth.uid() = provider_id);

CREATE POLICY "Offer participants can update offers"
ON public.offers FOR UPDATE TO authenticated
USING (auth.uid() = client_id OR auth.uid() = provider_id)
WITH CHECK (auth.uid() = client_id OR auth.uid() = provider_id);

-- 8. SERVICE_CONTRACTS: contratos generados al aceptar una oferta
GRANT SELECT, INSERT, UPDATE ON public.service_contracts TO authenticated;
ALTER TABLE public.service_contracts ENABLE ROW LEVEL SECURITY;

DO $$
DECLARE pol record;
BEGIN
    FOR pol IN
        SELECT policyname
        FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'service_contracts'
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON public.service_contracts', pol.policyname);
    END LOOP;
END $$;

CREATE POLICY "Contract participants can view contracts"
ON public.service_contracts FOR SELECT TO authenticated
USING (auth.uid() = client_id OR auth.uid() = provider_id);

CREATE POLICY "Contract participants can create contracts"
ON public.service_contracts FOR INSERT TO authenticated
WITH CHECK (auth.uid() = client_id OR auth.uid() = provider_id);

CREATE POLICY "Contract participants can update contracts"
ON public.service_contracts FOR UPDATE TO authenticated
USING (auth.uid() = client_id OR auth.uid() = provider_id)
WITH CHECK (auth.uid() = client_id OR auth.uid() = provider_id);

-- 9. NOTIFICATIONS: notificaciones de ofertas, contraofertas y comentarios
GRANT SELECT, INSERT, UPDATE ON public.notifications TO authenticated;
ALTER TABLE public.notifications ENABLE ROW LEVEL SECURITY;

DO $$
DECLARE pol record;
BEGIN
    FOR pol IN
        SELECT policyname
        FROM pg_policies
        WHERE schemaname = 'public' AND tablename = 'notifications'
    LOOP
        EXECUTE format('DROP POLICY IF EXISTS %I ON public.notifications', pol.policyname);
    END LOOP;
END $$;

CREATE POLICY "Users can view own notifications"
ON public.notifications FOR SELECT TO authenticated
USING (auth.uid() = recipient_id);

CREATE POLICY "Authenticated users can send notifications"
ON public.notifications FOR INSERT TO authenticated
WITH CHECK (actor_id IS NULL OR auth.uid() = actor_id);

CREATE POLICY "Users can update own notifications"
ON public.notifications FOR UPDATE TO authenticated
USING (auth.uid() = recipient_id)
WITH CHECK (auth.uid() = recipient_id);

DO $$
BEGIN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.notifications;
EXCEPTION
    WHEN duplicate_object THEN NULL;
    WHEN insufficient_privilege THEN NULL;
    WHEN undefined_object THEN NULL;
END $$;
