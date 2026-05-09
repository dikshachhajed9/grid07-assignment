-- Optional: create indexes for performance
-- JPA/Hibernate handles table creation via ddl-auto=update
-- These indexes improve query performance for common access patterns

-- Indexes will be applied after Hibernate creates the tables on first boot.
-- You can manually run these or Hibernate will apply @Index annotations from entities.

-- Example: if you want to pre-create manually:
-- CREATE INDEX IF NOT EXISTS idx_post_author ON posts(author_id);
-- CREATE INDEX IF NOT EXISTS idx_comment_post ON comments(post_id);
-- CREATE INDEX IF NOT EXISTS idx_comment_parent ON comments(parent_comment_id);
-- CREATE INDEX IF NOT EXISTS idx_post_like_post ON post_likes(post_id);
-- CREATE INDEX IF NOT EXISTS idx_post_like_user ON post_likes(user_id);
