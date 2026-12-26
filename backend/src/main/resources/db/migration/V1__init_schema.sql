CREATE TABLE media_objects (
    id UUID PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    media_type VARCHAR(32) NOT NULL,
    content_type VARCHAR(128) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    object_key VARCHAR(512) NOT NULL UNIQUE,
    size_bytes BIGINT NOT NULL,
    page_count INTEGER,
    duration_seconds INTEGER,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_media_objects_type_created ON media_objects (media_type, created_at DESC);

CREATE TABLE comments (
    id UUID PRIMARY KEY,
    media_object_id UUID NOT NULL REFERENCES media_objects(id) ON DELETE CASCADE,
    author VARCHAR(120) NOT NULL,
    content TEXT NOT NULL,
    page_number INTEGER,
    video_timestamp_seconds INTEGER,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_comments_media_created ON comments (media_object_id, created_at ASC);

CREATE TABLE comment_audit_entries (
    id UUID PRIMARY KEY,
    comment_id UUID NOT NULL,
    media_object_id UUID NOT NULL REFERENCES media_objects(id) ON DELETE CASCADE,
    action VARCHAR(32) NOT NULL,
    actor VARCHAR(120) NOT NULL,
    previous_content TEXT,
    new_content TEXT,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_comment_audit_media_occurred ON comment_audit_entries (media_object_id, occurred_at DESC);
CREATE INDEX idx_comment_audit_comment_occurred ON comment_audit_entries (comment_id, occurred_at ASC);
