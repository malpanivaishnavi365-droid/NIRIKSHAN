package com.nirikshan.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing a Rough Measurement Notebook issued to a site Junior Engineer.
 * Maps to table: mb_rough_notebooks
 */
@Entity
@Table(name = "mb_rough_notebooks")
public class MbRoughNotebook {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_record_id")
    private EvidenceRecord evidenceRecord;

    @Column(name = "notebook_number", length = 64, nullable = false)
    private String notebookNumber;

    @Column(name = "issued_to_je", length = 128, nullable = false)
    private String issuedToJe;

    @Column(name = "issued_date")
    private LocalDate issuedDate;

    @OneToMany(mappedBy = "notebook", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RoughNote> roughNotes = new ArrayList<>();

    public MbRoughNotebook() {
    }

    public MbRoughNotebook(UUID id, Project project, String notebookNumber, String issuedToJe) {
        this.id = id;
        this.project = project;
        this.notebookNumber = notebookNumber;
        this.issuedToJe = issuedToJe;
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    public void addRoughNote(RoughNote note) {
        roughNotes.add(note);
        note.setNotebook(this);
    }

    public void removeRoughNote(RoughNote note) {
        roughNotes.remove(note);
        note.setNotebook(null);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public EvidenceRecord getEvidenceRecord() {
        return evidenceRecord;
    }

    public void setEvidenceRecord(EvidenceRecord evidenceRecord) {
        this.evidenceRecord = evidenceRecord;
    }

    public String getNotebookNumber() {
        return notebookNumber;
    }

    public void setNotebookNumber(String notebookNumber) {
        this.notebookNumber = notebookNumber;
    }

    public String getIssuedToJe() {
        return issuedToJe;
    }

    public void setIssuedToJe(String issuedToJe) {
        this.issuedToJe = issuedToJe;
    }

    public LocalDate getIssuedDate() {
        return issuedDate;
    }

    public void setIssuedDate(LocalDate issuedDate) {
        this.issuedDate = issuedDate;
    }

    public List<RoughNote> getRoughNotes() {
        return roughNotes;
    }

    public void setRoughNotes(List<RoughNote> roughNotes) {
        this.roughNotes = roughNotes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MbRoughNotebook that = (MbRoughNotebook) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "MbRoughNotebook{" +
                "id=" + id +
                ", notebookNumber='" + notebookNumber + '\'' +
                ", issuedToJe='" + issuedToJe + '\'' +
                ", issuedDate=" + issuedDate +
                '}';
    }
}
