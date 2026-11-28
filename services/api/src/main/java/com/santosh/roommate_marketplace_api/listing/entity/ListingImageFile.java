package com.santosh.roommate_marketplace_api.listing.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;

/** Bytes of an uploaded listing image, kept apart from listing_images so list queries never load them. */
@Entity
@Table(name = "listing_image_files")
public class ListingImageFile {

    @Id
    @Column(name = "image_id")
    private Long imageId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "image_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ListingImage image;

    @Column(name = "content_type", nullable = false, length = 30)
    private String contentType;

    @JdbcTypeCode(SqlTypes.LONGVARBINARY)
    @Column(name = "data", nullable = false)
    private byte[] data;

    protected ListingImageFile() {
    }

    public ListingImageFile(ListingImage image, String contentType, byte[] data) {
        this.image = image;
        this.contentType = contentType;
        this.data = data;
    }

    public Long getImageId() { return imageId; }
    public ListingImage getImage() { return image; }
    public String getContentType() { return contentType; }
    public byte[] getData() { return data; }
}
