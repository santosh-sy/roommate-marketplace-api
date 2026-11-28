package com.santosh.roommate_marketplace_api.maintenance.entity;

import com.santosh.roommate_marketplace_api.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** A photo referenced by URL, matching how listing images are stored. */
@Entity
@Table(name = "maintenance_attachments", indexes = @Index(name = "idx_maintenance_attachments_request", columnList = "request_id"))
public class MaintenanceAttachment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false)
    private MaintenanceRequest request;

    @Column(nullable = false, length = 500)
    private String url;

    public MaintenanceRequest getRequest() { return request; }
    public void setRequest(MaintenanceRequest request) { this.request = request; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
}
