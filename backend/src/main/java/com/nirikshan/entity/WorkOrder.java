package com.nirikshan.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an executed Work Order awarded to a contractor for a project.
 * Maps to table: work_orders
 */
@Entity
@Table(name = "work_orders")
public class WorkOrder {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contractor_id", nullable = false)
    private ContractorRecord contractor;

    @Column(name = "work_order_number", length = 128, nullable = false)
    private String workOrderNumber;

    @Column(name = "awarded_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal awardedAmount;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "stipulated_start_date", nullable = false)
    private LocalDate stipulatedStartDate;

    @Column(name = "stipulated_completion_date", nullable = false)
    private LocalDate stipulatedCompletionDate;

    @Column(name = "document_reference_uri", columnDefinition = "TEXT")
    private String documentReferenceUri;

    public WorkOrder() {
    }

    public WorkOrder(UUID id, Project project, ContractorRecord contractor, String workOrderNumber,
                     BigDecimal awardedAmount, LocalDate issueDate, LocalDate stipulatedStartDate,
                     LocalDate stipulatedCompletionDate) {
        this.id = id;
        this.project = project;
        this.contractor = contractor;
        this.workOrderNumber = workOrderNumber;
        this.awardedAmount = awardedAmount;
        this.issueDate = issueDate;
        this.stipulatedStartDate = stipulatedStartDate;
        this.stipulatedCompletionDate = stipulatedCompletionDate;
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

    public Project getProject() {
        return project;
    }

    public void setProject(Project project) {
        this.project = project;
    }

    public ContractorRecord getContractor() {
        return contractor;
    }

    public void setContractor(ContractorRecord contractor) {
        this.contractor = contractor;
    }

    public String getWorkOrderNumber() {
        return workOrderNumber;
    }

    public void setWorkOrderNumber(String workOrderNumber) {
        this.workOrderNumber = workOrderNumber;
    }

    public BigDecimal getAwardedAmount() {
        return awardedAmount;
    }

    public void setAwardedAmount(BigDecimal awardedAmount) {
        this.awardedAmount = awardedAmount;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public LocalDate getStipulatedStartDate() {
        return stipulatedStartDate;
    }

    public void setStipulatedStartDate(LocalDate stipulatedStartDate) {
        this.stipulatedStartDate = stipulatedStartDate;
    }

    public LocalDate getStipulatedCompletionDate() {
        return stipulatedCompletionDate;
    }

    public void setStipulatedCompletionDate(LocalDate stipulatedCompletionDate) {
        this.stipulatedCompletionDate = stipulatedCompletionDate;
    }

    public String getDocumentReferenceUri() {
        return documentReferenceUri;
    }

    public void setDocumentReferenceUri(String documentReferenceUri) {
        this.documentReferenceUri = documentReferenceUri;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        WorkOrder workOrder = (WorkOrder) o;
        return id != null && Objects.equals(id, workOrder.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "WorkOrder{" +
                "id=" + id +
                ", workOrderNumber='" + workOrderNumber + '\'' +
                ", awardedAmount=" + awardedAmount +
                ", issueDate=" + issueDate +
                ", stipulatedStartDate=" + stipulatedStartDate +
                ", stipulatedCompletionDate=" + stipulatedCompletionDate +
                '}';
    }
}
