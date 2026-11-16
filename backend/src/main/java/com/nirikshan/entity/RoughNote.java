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
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an individual dated field observation note inside a Rough Measurement Notebook.
 * Maps to table: rough_notes
 */
@Entity
@Table(name = "rough_notes")
public class RoughNote {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "notebook_id", nullable = false)
    private MbRoughNotebook notebook;

    @Column(name = "inspection_date", nullable = false)
    private LocalDate inspectionDate;

    @Column(name = "raw_notes_text", columnDefinition = "TEXT", nullable = false)
    private String rawNotesText;

    @Column(name = "page_reference", length = 32)
    private String pageReference;

    @Column(name = "created_at")
    private OffsetDateTime createdAt;

    public RoughNote() {
    }

    public RoughNote(UUID id, MbRoughNotebook notebook, LocalDate inspectionDate, String rawNotesText) {
        this.id = id;
        this.notebook = notebook;
        this.inspectionDate = inspectionDate;
        this.rawNotesText = rawNotesText;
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

    public MbRoughNotebook getNotebook() {
        return notebook;
    }

    public void setNotebook(MbRoughNotebook notebook) {
        this.notebook = notebook;
    }

    public LocalDate getInspectionDate() {
        return inspectionDate;
    }

    public void setInspectionDate(LocalDate inspectionDate) {
        this.inspectionDate = inspectionDate;
    }

    public String getRawNotesText() {
        return rawNotesText;
    }

    public void setRawNotesText(String rawNotesText) {
        this.rawNotesText = rawNotesText;
    }

    public String getPageReference() {
        return pageReference;
    }

    public void setPageReference(String pageReference) {
        this.pageReference = pageReference;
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
        RoughNote roughNote = (RoughNote) o;
        return id != null && Objects.equals(id, roughNote.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "RoughNote{" +
                "id=" + id +
                ", inspectionDate=" + inspectionDate +
                ", pageReference='" + pageReference + '\'' +
                '}';
    }
}
