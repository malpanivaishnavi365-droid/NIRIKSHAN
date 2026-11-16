package com.nirikshan.repository;

import com.nirikshan.entity.PaymentVoucher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for PaymentVoucher (payment_vouchers table).
 */
@Repository
public interface PaymentVoucherRepository extends JpaRepository<PaymentVoucher, UUID> {

    Optional<PaymentVoucher> findByVoucherNumber(String voucherNumber);

    List<PaymentVoucher> findByBillId(UUID billId);
}
