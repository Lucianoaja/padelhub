package com.padelhub.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What a member owes (or gets back). An invoice is not a payment: one invoice can be paid
 * in several payments, and the balance is "invoiced minus paid".
 */
@Entity
@Table(name = "invoice")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne
    @JoinColumn(name = "reservation_id")
    private Reservation reservation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvoiceType type;

    // Always positive. The type says if the member pays it or receives it.
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL)
    private List<Payment> payments = new ArrayList<>();

    protected Invoice() {
    }

    public Invoice(Member member, Reservation reservation, InvoiceType type, BigDecimal amount,
                   LocalDateTime issuedAt) {
        this.member = member;
        this.reservation = reservation;
        this.type = type;
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        this.issuedAt = issuedAt;
    }

    public void addPayment(Payment payment) {
        payment.setInvoice(this);
        payments.add(payment);
    }

    public BigDecimal getTotalPaid() {
        BigDecimal total = new BigDecimal("0.00");
        for (Payment payment : payments) {
            total = total.add(payment.getAmount());
        }
        return total;
    }

    /**
     * True if the member is expected to pay this invoice. A REFUND is money going back to the member,
     * and the CHARGE of a cancelled or no-show reservation has been replaced by its fee and refund.
     */
    public boolean isPayable() {
        if (type == InvoiceType.REFUND) {
            return false;
        }
        return type != InvoiceType.CHARGE || reservation == null || reservation.isChargedInFull();
    }

    /** What the member still has to pay on this invoice: 0.00 when it is not (or no longer) payable. */
    public BigDecimal getOutstanding() {
        if (!isPayable()) {
            return new BigDecimal("0.00");
        }
        return amount.subtract(getTotalPaid());
    }

    public Long getId() {
        return id;
    }

    public Member getMember() {
        return member;
    }

    public Reservation getReservation() {
        return reservation;
    }

    public InvoiceType getType() {
        return type;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    /** Read-only view: payments must be added with addPayment(). */
    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }
}
