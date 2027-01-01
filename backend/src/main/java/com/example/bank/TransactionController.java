package com.example.bank;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping("/deposit")
    @PreAuthorize("hasAnyRole('CUSTOMER','TELLER','MANAGER','ADMIN')")
    public TransactionResponse deposit(@Valid @RequestBody TransactionRequest request, Authentication auth) {
        return transactionService.deposit(request, auth.getName());
    }

    @PostMapping("/withdraw")
    @PreAuthorize("hasAnyRole('CUSTOMER','TELLER','MANAGER','ADMIN')")
    public TransactionResponse withdraw(@Valid @RequestBody TransactionRequest request, Authentication auth) {
        return transactionService.withdraw(request, auth.getName());
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public TransactionResponse getTransaction(@PathVariable Long id, Authentication auth) {
        return transactionService.getTransaction(id, auth.getName());
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public Page<TransactionResponse> listTransactions(
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {
        LocalDateTime start = parseDate(startDate, false);
        LocalDateTime end = parseDate(endDate, true);
        return transactionService.listTransactions(auth.getName(), accountId, type, start, end, search, page, size);
    }

    @GetMapping("/export/pdf")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportPdf(
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String search,
            Authentication auth) {
        byte[] data = transactionService.exportPdf(auth.getName(), accountId, type,
                parseDate(startDate, false), parseDate(endDate, true), search);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transactions.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }

    @GetMapping("/export/excel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> exportExcel(
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String search,
            Authentication auth) {
        byte[] data = transactionService.exportExcel(auth.getName(), accountId, type,
                parseDate(startDate, false), parseDate(endDate, true), search);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transactions.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(data);
    }

    @GetMapping("/{id}/receipt")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> receipt(@PathVariable Long id, Authentication auth) {
        byte[] data = transactionService.receipt(id, auth.getName());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=receipt-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(data);
    }

    private LocalDateTime parseDate(String s, boolean endOfDay) {
        if (s == null || s.isBlank()) return null;
        try {
            LocalDateTime dt = LocalDateTime.parse(s, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            return dt;
        } catch (Exception e) {
            try {
                java.time.LocalDate d = java.time.LocalDate.parse(s, DateTimeFormatter.ISO_LOCAL_DATE);
                return endOfDay ? d.atTime(23, 59, 59) : d.atStartOfDay();
            } catch (Exception ex) {
                return null;
            }
        }
    }
}
