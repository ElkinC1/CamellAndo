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

-- 5. STORAGE (camellando-images): lectura pública y subida autenticada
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
