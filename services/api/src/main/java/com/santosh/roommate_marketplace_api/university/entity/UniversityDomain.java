package com.santosh.roommate_marketplace_api.university.entity;

import com.santosh.roommate_marketplace_api.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "university_domains")
public class UniversityDomain extends BaseEntity {

    @Column(nullable = false, unique = true, length = 255)
    private String domain;

    @Column(name = "university_name", nullable = false, length = 160)
    private String universityName;

    @Column(nullable = false)
    private boolean active = true;

    public String getDomain() {
        return domain;
    }

    public void setDomain(String domain) {
        this.domain = domain;
    }

    public String getUniversityName() {
        return universityName;
    }

    public void setUniversityName(String universityName) {
        this.universityName = universityName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
