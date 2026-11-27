package com.padelhub.service;

import com.padelhub.dto.AccountResponse;
import com.padelhub.dto.InvoiceResponse;
import com.padelhub.dto.PaymentRequest;
import com.padelhub.exception.InvalidPaymentException;
import com.padelhub.exception.InvoiceNotFoundException;
import com.padelhub.exception.UnauthorizedActionException;
import com.padelhub.model.AppUser;
import com.padelhub.model.AuditAction;
import com.padelhub.model.Invoice;
import com.padelhub.model.InvoiceType;
import com.padelhub.model.Member;
import com.padelhub.model.Payment;
import com.padelhub.model.PlayerShare;
import com.padelhub.model.Reservation;
import com.padelhub.model.Role;
import com.padelhub.repository.InvoiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Invoices, payments and balances, which are three different things:
 * an invoice says what a member owes (CHARGE, CANCELLATION_FEE) or gets back (REFUND),
 * a payment is money received for one invoice, and the balance is total invoiced - total paid.
 * The RECEPTIONIST records payments. A MEMBER sees only their own invoices; the RECEPTIONIST and MANAGER
 * see anyone's. Payments, refunds and cancellation fees are written to the audit log.
 */
@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final MemberService memberService;
    private final AuditService auditService;

    public InvoiceService(InvoiceRepository invoiceRepository, MemberService memberService,
                          AuditService auditService) {
        this.invoiceRepository = invoiceRepository;
        this.memberService = memberService;
        this.auditService = auditService;
    }

    /** One CHARGE invoice per player for their share, in the same order as the players. */
    @Transactional
    public List<Invoice> chargePlayers(Reservation reservation) {
        List<Invoice> charges = new ArrayList<>();
        for (PlayerShare share : reservation.getPlayers()) {
            charges.add(chargePlayer(reservation, share.getMember(), share.getShareAmount()));
        }
        return charges;
    }

    /** A CHARGE invoice for one player, e.g. a member who joins a group clinic. */
    @Transactional
    public Invoice chargePlayer(Reservation reservation, Member member, BigDecimal amount) {
        Invoice charge = new Invoice(member, reservation, InvoiceType.CHARGE, amount, LocalDateTime.now());
        return invoiceRepository.save(charge);
    }

    /**
     * Called for each player once a reservation is cancelled or marked NO_SHOW. From then on their CHARGE
     * no longer counts (Invoice.isPayable), so whatever they paid comes back as a REFUND and the fee,
     * if there is one, is a new CANCELLATION_FEE invoice. currentUser is who cancelled or marked the no-show.
     * Returns the new invoices.
     * Refunding everything and invoicing the fee on its own keeps every invoice simple: paid, or not.
     */
    @Transactional
    public List<Invoice> replaceChargeWithFee(Reservation reservation, PlayerShare share, BigDecimal fee,
                                              AppUser currentUser) {
        List<Invoice> issued = new ArrayList<>();
        if (share.getAmountPaid().signum() > 0) {
            issued.add(issue(reservation, share.getMember(), InvoiceType.REFUND, share.getAmountPaid(),
                    AuditAction.REFUND_ISSUED, currentUser));
        }
        if (fee.signum() > 0) {
            issued.add(issue(reservation, share.getMember(), InvoiceType.CANCELLATION_FEE, fee,
                    AuditAction.CANCELLATION_FEE_ISSUED, currentUser));
        }
        return issued;
    }

    /** The RECEPTIONIST records money received. An invoice can be paid in several parts, never above its amount. */
    @Transactional
    public Invoice recordPayment(Long invoiceId, PaymentRequest request, AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "record payments", Role.RECEPTIONIST);
        Invoice invoice = findInvoice(invoiceId);
        checkCanBePaid(invoice, request.amount());

        String paidBefore = invoice.getTotalPaid() + " of " + invoice.getAmount() + " paid";
        Payment payment = new Payment(request.amount(), request.method(), LocalDateTime.now(), currentUser);
        invoice.addPayment(payment);
        // A charge is the price of one player's share, so the share also shows how much of it is paid
        if (invoice.getType() == InvoiceType.CHARGE) {
            PlayerShare share = invoice.getReservation().getShareOf(invoice.getMember());
            share.setAmountPaid(share.getAmountPaid().add(request.amount()));
        }
        Invoice saved = invoiceRepository.save(invoice);
        auditService.record(currentUser, AuditAction.PAYMENT_RECORDED, saved.getId(), paidBefore,
                saved.getTotalPaid() + " of " + saved.getAmount() + " paid (" + payment.getAmount() + " "
                        + payment.getMethod() + ")");
        return saved;
    }

    /** The RECEPTIONIST and MANAGER can see any member's invoices; a MEMBER only their own. */
    public AccountResponse getAccount(Long memberId, AppUser currentUser) {
        if (currentUser.hasRole(Role.MEMBER)) {
            Member me = memberService.getMyProfile(currentUser);
            if (!memberId.equals(me.getId())) {
                throw new UnauthorizedActionException("Members can only see their own invoices");
            }
            return buildAccount(me);
        }
        RoleCheck.requireRole(currentUser, "see members' invoices", Role.RECEPTIONIST, Role.MANAGER);
        return buildAccount(memberService.getMember(memberId, currentUser));
    }

    public AccountResponse getMyAccount(AppUser currentUser) {
        RoleCheck.requireRole(currentUser, "list their own invoices (only members have them)", Role.MEMBER);
        return buildAccount(memberService.getMyProfile(currentUser));
    }

    /** Outstanding balance = total invoiced - total paid, counting only the invoices the member has to pay. */
    private AccountResponse buildAccount(Member member) {
        List<Invoice> invoices = invoiceRepository.findByMemberIdOrderByIssuedAtAscIdAsc(member.getId());
        BigDecimal totalInvoiced = new BigDecimal("0.00");
        BigDecimal totalPaid = new BigDecimal("0.00");
        BigDecimal totalRefunded = new BigDecimal("0.00");
        for (Invoice invoice : invoices) {
            if (invoice.isPayable()) {
                totalInvoiced = totalInvoiced.add(invoice.getAmount());
                totalPaid = totalPaid.add(invoice.getTotalPaid());
            } else if (invoice.getType() == InvoiceType.REFUND) {
                totalRefunded = totalRefunded.add(invoice.getAmount());
            }
        }
        List<InvoiceResponse> lines = invoices.stream().map(InvoiceResponse::from).toList();
        return new AccountResponse(member.getId(), member.getMemberCode(), member.getUser().getFullName(),
                totalInvoiced, totalPaid, totalInvoiced.subtract(totalPaid), totalRefunded, lines);
    }

    // Saves a refund or fee invoice and writes it to the audit log
    private Invoice issue(Reservation reservation, Member member, InvoiceType type, BigDecimal amount,
                          AuditAction action, AppUser currentUser) {
        Invoice saved = invoiceRepository.save(new Invoice(member, reservation, type, amount, LocalDateTime.now()));
        auditService.record(currentUser, action, saved.getId(), null, amount + " for " + member.getMemberCode()
                + ", reservation " + reservation.getId());
        return saved;
    }

    private void checkCanBePaid(Invoice invoice, BigDecimal amount) {
        if (invoice.getType() == InvoiceType.REFUND) {
            throw new InvalidPaymentException("Invoice " + invoice.getId()
                    + " is a refund: money the club gives back, not money to pay");
        }
        if (!invoice.isPayable()) {
            throw new InvalidPaymentException("Invoice " + invoice.getId() + " is the charge of a "
                    + invoice.getReservation().getStatus() + " reservation. Its fee and refund replace it");
        }
        BigDecimal outstanding = invoice.getOutstanding();
        if (amount.compareTo(outstanding) > 0) {
            throw new InvalidPaymentException("A payment of " + amount + " is more than the " + outstanding
                    + " still owed on invoice " + invoice.getId());
        }
    }

    private Invoice findInvoice(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new InvoiceNotFoundException("Invoice " + id + " not found"));
    }
}
