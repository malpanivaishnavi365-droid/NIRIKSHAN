package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an Implementing Agency (e.g., PWD, RES, CPWD, Irrigation, ULB).
 * Maps to table: implementing_agencies
 */
@Entity
@Table(name = "implementing_agencies")
public class ImplementingAgency {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "agency_name", length = 128, nullable = false)
    private String agencyName;

    @Column(name = "agency_type", length = 64, nullable = false)
    private String agencyType;

    @Column(name = "district", length = 64, nullable = false)
    private String district;

    @Column(name = "state", length = 64, nullable = false)
    private String state;

    public ImplementingAgency() {
    }

    public ImplementingAgency(UUID id, String agencyName, String agencyType, String district, String state) {
        this.id = id;
        this.agencyName = agencyName;
        this.agencyType = agencyType;
        this.district = district;
        this.state = state;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getAgencyName() {
        return agencyName;
    }

    public void setAgencyName(String agencyName) {
        this.agencyName = agencyName;
    }

    public String getAgencyType() {
        return agencyType;
    }

    public void setAgencyType(String agencyType) {
        this.agencyType = agencyType;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ImplementingAgency that = (ImplementingAgency) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "ImplementingAgency{" +
                "id=" + id +
                ", agencyName='" + agencyName + '\'' +
                ", agencyType='" + agencyType + '\'' +
                ", district='" + district + '\'' +
                ", state='" + state + '\'' +
                '}';
    }
}
