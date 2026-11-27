package com.padelhub.repository;

import com.padelhub.model.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    /** A member's invoices, oldest first. The id breaks ties between invoices issued at the same moment. */
    List<Invoice> findByMemberIdOrderByIssuedAtAscIdAsc(Long memberId);
}
