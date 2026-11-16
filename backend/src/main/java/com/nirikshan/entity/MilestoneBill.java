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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Entity representing an engineering project milestone, running, CC, or final bill.
 * Maps to table: milestone_bills
 */
@Entity
@Table(name = "milestone_bills")
public class MilestoneBill {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_record_id")
    private EvidenceRecord evidenceRecord;

    @Column(name = "bill_number", length = 64, nullable = false)
    private String billNumber;

    @Column(name = "bill_type", length = 32, nullable = false)
    private String billType;

    @Column(name = "claimed_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal claimedAmount;

    @Column(name = "passed_amount", precision = 14, scale = 2, nullable = false)
    private BigDecimal passedAmount;

    @Column(name = "claimed_milestone_pct", precision = 5, scale = 2, nullable = false)
    private BigDecimal claimedMilestonePct;

    @Column(name = "submission_date", nullable = false)
    private LocalDate submissionDate;

    @Column(name = "approval_date")
    private LocalDate approvalDate;

    @Column(name = "status", length = 32, nullable = false)
    private String status = "SUBMITTED";

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BillItem> billItems = new ArrayList<>();

    @OneToMany(mappedBy = "bill")
    private List<PaymentVoucher> paymentVouchers = new ArrayList<>();

    public MilestoneBill() {
    }

    public MilestoneBill(UUID id, Project project, String billNumber, String billType,
                         BigDecimal claimedAmount, BigDecimal passedAmount, BigDecimal claimedMilestonePct,
                         LocalDate submissionDate) {
        this.id = id;
        this.project = project;
        this.billNumber = billNumber;
        this.billType = billType;
        this.claimedAmount = claimedAmount;
        this.passedAmount = passedAmount;
        this.claimedMilestonePct = claimedMilestonePct;
        this.submissionDate = submissionDate;
        this.status = "SUBMITTED";
    }

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.status == null) {
            this.status = "SUBMITTED";
        }
    }

    public void addBillItem(BillItem item) {
        billItems.add(item);
        item.setBill(this);
    }

    public void removeBillItem(BillItem item) {
        billItems.remove(item);
        item.setBill(null);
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

    public String getBillNumber() {
        return billNumber;
    }

    public void setBillNumber(String billNumber) {
        this.billNumber = billNumber;
    }

    public String getBillType() {
        return billType;
    }

    public void setBillType(String billType) {
        this.billType = billType;
    }

    public BigDecimal getClaimedAmount() {
        return claimedAmount;
    }

    public void setClaimedAmount(BigDecimal claimedAmount) {
        this.claimedAmount = claimedAmount;
    }

    public BigDecimal getPassedAmount() {
        return passedAmount;
    }

    public void setPassedAmount(BigDecimal passedAmount) {
        this.passedAmount = passedAmount;
    }

    public BigDecimal getClaimedMilestonePct() {
        return claimedMilestonePct;
    }

    public void setClaimedMilestonePct(BigDecimal claimedMilestonePct) {
        this.claimedMilestonePct = claimedMilestonePct;
    }

    public LocalDate getSubmissionDate() {
        return submissionDate;
    }

    public void setSubmissionDate(LocalDate submissionDate) {
        this.submissionDate = submissionDate;
    }

    public LocalDate getApprovalDate() {
        return approvalDate;
    }

    public void setApprovalDate(LocalDate approvalDate) {
        this.approvalDate = approvalDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public List<BillItem> getBillItems() {
        return billItems;
    }

    public void setBillItems(List<BillItem> billItems) {
        this.billItems = billItems;
    }

    public List<PaymentVoucher> getPaymentVouchers() {
        return paymentVouchers;
    }

    public void setPaymentVouchers(List<PaymentVoucher> paymentVouchers) {
        this.paymentVouchers = paymentVouchers;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MilestoneBill that = (MilestoneBill) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "MilestoneBill{" +
                "id=" + id +
                ", billNumber='" + billNumber + '\'' +
                ", billType='" + billType + '\'' +
                ", claimedAmount=" + claimedAmount +
                ", passedAmount=" + passedAmount +
                ", claimedMilestonePct=" + claimedMilestonePct +
                ", submissionDate=" + submissionDate +
                ", status='" + status + '\'' +
                '}';
    }
}
