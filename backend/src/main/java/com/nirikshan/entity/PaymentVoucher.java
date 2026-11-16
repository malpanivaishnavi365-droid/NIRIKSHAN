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
 * Entity representing an individual disbursement voucher linked to a Milestone/Running Bill.
 * Maps to table: payment_vouchers
 */
@Entity
@Table(name = "payment_vouchers")
public class PaymentVoucher {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private MilestoneBill bill;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evidence_record_id")
    private EvidenceRecord evidenceRecord;

    @Column(name = "voucher_number", length = 64, unique = true, nullable = false)
    private String voucherNumber;

    @Column(name = "pfms_ref_number", length = 64)
    private String pfmsRefNumber;

    @Column(name = "amount_paid", precision = 14, scale = 2, nullable = false)
    private BigDecimal amountPaid;

    @Column(name = "payment_date", nullable = false)
    private LocalDate paymentDate;

    public PaymentVoucher() {
    }

    public PaymentVoucher(UUID id, MilestoneBill bill, String voucherNumber,
                          BigDecimal amountPaid, LocalDate paymentDate) {
        this.id = id;
        this.bill = bill;
        this.voucherNumber = voucherNumber;
        this.amountPaid = amountPaid;
        this.paymentDate = paymentDate;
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

    public MilestoneBill getBill() {
        return bill;
    }

    public void setBill(MilestoneBill bill) {
        this.bill = bill;
    }

    public EvidenceRecord getEvidenceRecord() {
        return evidenceRecord;
    }

    public void setEvidenceRecord(EvidenceRecord evidenceRecord) {
        this.evidenceRecord = evidenceRecord;
    }

    public String getVoucherNumber() {
        return voucherNumber;
    }

    public void setVoucherNumber(String voucherNumber) {
        this.voucherNumber = voucherNumber;
    }

    public String getPfmsRefNumber() {
        return pfmsRefNumber;
    }

    public void setPfmsRefNumber(String pfmsRefNumber) {
        this.pfmsRefNumber = pfmsRefNumber;
    }

    public BigDecimal getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(BigDecimal amountPaid) {
        this.amountPaid = amountPaid;
    }

    public LocalDate getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(LocalDate paymentDate) {
        this.paymentDate = paymentDate;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PaymentVoucher that = (PaymentVoucher) o;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "PaymentVoucher{" +
                "id=" + id +
                ", voucherNumber='" + voucherNumber + '\'' +
                ", pfmsRefNumber='" + pfmsRefNumber + '\'' +
                ", amountPaid=" + amountPaid +
                ", paymentDate=" + paymentDate +
                '}';
    }
}
