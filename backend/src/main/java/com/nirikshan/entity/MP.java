package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing a Member of Parliament (Lok Sabha or Rajya Sabha).
 * Maps to table: members_of_parliament
 */
@Entity
@Table(name = "members_of_parliament")
public class MP {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_record_ref")
    private ImportedSourceRecord sourceRecordRef;

    @Column(name = "full_name", length = 128, nullable = false)
    private String fullName;

    @Column(name = "house", length = 32, nullable = false)
    private String house;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "constituency_id")
    private Constituency constituency;

    @Column(name = "tenure_start", nullable = false)
    private LocalDate tenureStart;

    @Column(name = "tenure_end")
    private LocalDate tenureEnd;

    @Column(name = "nodal_district", length = 64, nullable = false)
    private String nodalDistrict;

    public MP() {
    }

    public MP(UUID id, String fullName, String house, LocalDate tenureStart, String nodalDistrict) {
        this.id = id;
        this.fullName = fullName;
        this.house = house;
        this.tenureStart = tenureStart;
        this.nodalDistrict = nodalDistrict;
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

    public ImportedSourceRecord getSourceRecordRef() {
        return sourceRecordRef;
    }

    public void setSourceRecordRef(ImportedSourceRecord sourceRecordRef) {
        this.sourceRecordRef = sourceRecordRef;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getHouse() {
        return house;
    }

    public void setHouse(String house) {
        this.house = house;
    }

    public Constituency getConstituency() {
        return constituency;
    }

    public void setConstituency(Constituency constituency) {
        this.constituency = constituency;
    }

    public LocalDate getTenureStart() {
        return tenureStart;
    }

    public void setTenureStart(LocalDate tenureStart) {
        this.tenureStart = tenureStart;
    }

    public LocalDate getTenureEnd() {
        return tenureEnd;
    }

    public void setTenureEnd(LocalDate tenureEnd) {
        this.tenureEnd = tenureEnd;
    }

    public String getNodalDistrict() {
        return nodalDistrict;
    }

    public void setNodalDistrict(String nodalDistrict) {
        this.nodalDistrict = nodalDistrict;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MP mp = (MP) o;
        return id != null && Objects.equals(id, mp.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "MP{" +
                "id=" + id +
                ", fullName='" + fullName + '\'' +
                ", house='" + house + '\'' +
                ", nodalDistrict='" + nodalDistrict + '\'' +
                ", tenureStart=" + tenureStart +
                ", tenureEnd=" + tenureEnd +
                '}';
    }
}
