package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing a District Authority (District Collector/Magistrate).
 * Maps to table: district_authorities
 */
@Entity
@Table(name = "district_authorities")
public class DistrictAuthority {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "district_name", length = 64, nullable = false)
    private String districtName;

    @Column(name = "state", length = 64, nullable = false)
    private String state;

    @Column(name = "collector_designation", length = 64)
    private String collectorDesignation = "DISTRICT_MAGISTRATE";

    @Column(name = "office_address", columnDefinition = "TEXT")
    private String officeAddress;

    public DistrictAuthority() {
    }

    public DistrictAuthority(UUID id, String districtName, String state, String collectorDesignation, String officeAddress) {
        this.id = id;
        this.districtName = districtName;
        this.state = state;
        this.collectorDesignation = collectorDesignation != null ? collectorDesignation : "DISTRICT_MAGISTRATE";
        this.officeAddress = officeAddress;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.collectorDesignation == null) {
            this.collectorDesignation = "DISTRICT_MAGISTRATE";
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getDistrictName() {
        return districtName;
    }

    public void setDistrictName(String districtName) {
        this.districtName = districtName;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getCollectorDesignation() {
        return collectorDesignation;
    }

    public void setCollectorDesignation(String collectorDesignation) {
        this.collectorDesignation = collectorDesignation;
    }

    public String getOfficeAddress() {
        return officeAddress;
    }

    public void setOfficeAddress(String officeAddress) {
        this.officeAddress = officeAddress;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DistrictAuthority that = (DistrictAuthority) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "DistrictAuthority{" +
                "id=" + id +
                ", districtName='" + districtName + '\'' +
                ", state='" + state + '\'' +
                ", collectorDesignation='" + collectorDesignation + '\'' +
                '}';
    }
}
