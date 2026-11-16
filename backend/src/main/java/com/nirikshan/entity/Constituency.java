package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.MultiPolygon;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an electoral constituency (Lok Sabha or Rajya Sabha representation).
 * Maps to table: constituencies
 */
@Entity
@Table(name = "constituencies")
public class Constituency {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_record_ref")
    private ImportedSourceRecord sourceRecordRef;

    @Column(name = "name", length = 128, nullable = false)
    private String name;

    @Column(name = "state", length = 64, nullable = false)
    private String state;

    @Column(name = "house_type", length = 32, nullable = false)
    private String houseType;

    @Column(name = "boundary_geom", columnDefinition = "geometry(MultiPolygon, 4326)")
    private MultiPolygon boundaryGeom;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public Constituency() {
    }

    public Constituency(UUID id, String name, String state, String houseType) {
        this.id = id;
        this.name = name;
        this.state = state;
        this.houseType = houseType;
        this.createdAt = OffsetDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public ImportedSourceRecord getSourceRecordRef() {
        return sourceRecordRef;
    }

    public void setSourceRecordRef(ImportedSourceRecord sourceRecordRef) {
        this.sourceRecordRef = sourceRecordRef;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getHouseType() {
        return houseType;
    }

    public void setHouseType(String houseType) {
        this.houseType = houseType;
    }

    public MultiPolygon getBoundaryGeom() {
        return boundaryGeom;
    }

    public void setBoundaryGeom(MultiPolygon boundaryGeom) {
        this.boundaryGeom = boundaryGeom;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Constituency that = (Constituency) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "Constituency{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", state='" + state + '\'' +
                ", houseType='" + houseType + '\'' +
                '}';
    }
}
