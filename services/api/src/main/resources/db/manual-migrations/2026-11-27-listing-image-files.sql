-- Uploaded listing photos, stored in the database. Run once on each environment.
CREATE TABLE IF NOT EXISTS listing_image_files (
    image_id     BIGINT PRIMARY KEY,
    content_type VARCHAR(30) NOT NULL,
    data         BYTEA NOT NULL,
    CONSTRAINT fk_listing_image_files_image FOREIGN KEY (image_id)
        REFERENCES listing_images (id) ON DELETE CASCADE
);
