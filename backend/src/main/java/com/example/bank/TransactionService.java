package com.example.bank;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.criteria.Predicate;

@Service
public class TransactionService {

    private final TransactionRecordRepository transactions;
    private final AccountRepository accounts;
    private final AppUserRepository appUsers;
    private final CustomerRepository customers;

    public TransactionService(TransactionRecordRepository transactions, AccountRepository accounts,
                              AppUserRepository appUsers, CustomerRepository customers) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.appUsers = appUsers;
        this.customers = customers;
    }

    @Transactional
    public TransactionResponse deposit(TransactionRequest request, String email) {
        // idempotency check
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            var existing = transactions.findByIdempotencyKey(request.idempotencyKey());
            if (existing.isPresent()) {
                return new TransactionResponse(existing.get());
            }
        }

        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Account account = resolveAccount(request.accountId(), email);

        BigDecimal newBalance = account.getBalance().add(request.amount());
        account.setBalance(newBalance);
        account.setUpdatedAt(LocalDateTime.now());
        accounts.save(account);

        TransactionRecord tx = new TransactionRecord();
        tx.setTransactionNumber(generateTransactionNumber());
        tx.setAccount(account);
        tx.setType(TransactionRecord.Type.DEPOSIT);
        tx.setAmount(request.amount());
        tx.setBalanceAfter(newBalance);
        tx.setDescription(request.description());
        tx.setCreatedAt(LocalDateTime.now());
        tx.setCreatedBy(appUser);
        tx.setIdempotencyKey(request.idempotencyKey());
        return new TransactionResponse(transactions.save(tx));
    }

    @Transactional
    public TransactionResponse withdraw(TransactionRequest request, String email) {
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            var existing = transactions.findByIdempotencyKey(request.idempotencyKey());
            if (existing.isPresent()) {
                return new TransactionResponse(existing.get());
            }
        }

        AppUser appUser = appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
        Account account = resolveAccount(request.accountId(), email);

        if (account.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient balance for withdrawal");
        }

        BigDecimal newBalance = account.getBalance().subtract(request.amount());
        account.setBalance(newBalance);
        account.setUpdatedAt(LocalDateTime.now());
        accounts.save(account);

        TransactionRecord tx = new TransactionRecord();
        tx.setTransactionNumber(generateTransactionNumber());
        tx.setAccount(account);
        tx.setType(TransactionRecord.Type.WITHDRAWAL);
        tx.setAmount(request.amount());
        tx.setBalanceAfter(newBalance);
        tx.setDescription(request.description());
        tx.setCreatedAt(LocalDateTime.now());
        tx.setCreatedBy(appUser);
        tx.setIdempotencyKey(request.idempotencyKey());
        return new TransactionResponse(transactions.save(tx));
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransaction(Long id, String email) {
        TransactionRecord tx = transactions.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found"));
        checkOwnership(tx, email);
        return new TransactionResponse(tx);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> listTransactions(String email, Long accountId, String type,
                                                     LocalDateTime startDate, LocalDateTime endDate,
                                                     String search, int page, int size) {
        Specification<TransactionRecord> spec = (root, query, cb) -> {
            Predicate p = cb.conjunction();
            // ownership: customer sees only own accounts
            AppUser appUser = appUsers.findByEmailIgnoreCase(email).orElse(null);
            if (appUser != null && appUser.getRole() == AppUser.Role.CUSTOMER) {
                // filter to accounts owned by this user
                p = cb.and(p, cb.equal(root.get("account").get("appUser").get("id"), appUser.getId()));
            }
            if (accountId != null) {
                p = cb.and(p, cb.equal(root.get("account").get("id"), accountId));
            }
            if (type != null && !type.isBlank()) {
                try {
                    TransactionRecord.Type t = TransactionRecord.Type.valueOf(type.toUpperCase());
                    p = cb.and(p, cb.equal(root.get("type"), t));
                } catch (IllegalArgumentException ignored) {
                }
            }
            if (startDate != null) {
                p = cb.and(p, cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDate != null) {
                p = cb.and(p, cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }
            if (search != null && !search.isBlank()) {
                String like = "%" + search.toLowerCase() + "%";
                Predicate searchPred = cb.or(
                        cb.like(cb.lower(root.get("transactionNumber")), like),
                        cb.like(cb.lower(root.get("description")), like),
                        cb.like(cb.lower(root.get("account").get("accountNumber")), like)
                );
                p = cb.and(p, searchPred);
            }
            return p;
        };

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return transactions.findAll(spec, pageable).map(TransactionResponse::new);
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(String email, Long accountId, String type, LocalDateTime startDate, LocalDateTime endDate, String search) {
        List<TransactionResponse> data = listTransactions(email, accountId, type, startDate, endDate, search, 0, 10000).getContent();
        return buildPdf(data);
    }

    @Transactional(readOnly = true)
    public byte[] exportExcel(String email, Long accountId, String type, LocalDateTime startDate, LocalDateTime endDate, String search) {
        List<TransactionResponse> data = listTransactions(email, accountId, type, startDate, endDate, search, 0, 10000).getContent();
        return buildExcel(data);
    }

    @Transactional(readOnly = true)
    public byte[] receipt(Long id, String email) {
        TransactionResponse tx = getTransaction(id, email);
        return buildReceiptPdf(tx);
    }

    private Account resolveAccount(Long accountId, String email) {
        //Account account = accounts.findById(accountId)
        Account account = accounts.findForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        // ownership check
        AppUser appUser = appUsers.findByEmailIgnoreCase(email).orElse(null);
        boolean isAdmin = appUser != null && (appUser.getRole() == AppUser.Role.ADMIN
                || appUser.getRole() == AppUser.Role.MANAGER || appUser.getRole() == AppUser.Role.TELLER);
        if (!isAdmin) {
            if (appUser == null || account.getAppUser() == null
                    || !account.getAppUser().getId().equals(appUser.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this account");
            }
        }
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw new AccountOperationException("Transactions only allowed on active accounts");
        }
        return account;
    }

    private void checkOwnership(TransactionRecord tx, String email) {
        AppUser appUser = appUsers.findByEmailIgnoreCase(email).orElse(null);
        if (appUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found");
        }
        boolean isStaff = appUser.getRole() == AppUser.Role.ADMIN
                || appUser.getRole() == AppUser.Role.MANAGER || appUser.getRole() == AppUser.Role.TELLER;
        if (!isStaff) {
            if (tx.getAccount() == null || tx.getAccount().getAppUser() == null
                    || !tx.getAccount().getAppUser().getId().equals(appUser.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this transaction");
            }
        }
    }

    private String generateTransactionNumber() {
        for (int i = 0; i < 10; i++) {
            String number = "TXN" + System.currentTimeMillis() + String.format("%03d", ThreadLocalRandom.current().nextInt(1000));
            // ensure uniqueness
            if (transactions.findByTransactionNumber(number).isEmpty()) {
                return number;
            }
        }
        throw new AccountOperationException("Failed to generate a unique transaction number");
    }

    // ---- PDF generation (minimal) ----
    private byte[] buildPdf(List<TransactionResponse> data) {
        StringBuilder sb = new StringBuilder();
        sb.append("Transaction History\n");
        sb.append("Generated: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))).append("\n\n");
        sb.append(String.format("%-22s %-10s %-16s %-12s %-14s %-20s%n", "Txn #", "Type", "Account", "Amount", "BalanceAfter", "Date"));
        for (TransactionResponse t : data) {
            sb.append(String.format("%-22s %-10s %-16s %-12s %-14s %-20s%n",
                    t.transactionNumber(), t.type(), t.accountNumber(),
                    t.amount(), t.balanceAfter(),
                    t.createdAt() != null ? t.createdAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) : ""));
        }
        return toPdf(sb.toString());
    }

    private byte[] buildReceiptPdf(TransactionResponse tx) {
        StringBuilder sb = new StringBuilder();
        sb.append("Transaction Receipt\n\n");
        sb.append("Transaction Number: ").append(tx.transactionNumber()).append("\n");
        sb.append("Type: ").append(tx.type()).append("\n");
        sb.append("Account: ").append(tx.accountNumber()).append("\n");
        sb.append("Amount: ").append(tx.amount()).append("\n");
        sb.append("Balance After: ").append(tx.balanceAfter()).append("\n");
        sb.append("Description: ").append(tx.description() == null ? "-" : tx.description()).append("\n");
        sb.append("Date: ").append(tx.createdAt() != null ? tx.createdAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "").append("\n");
        sb.append("Created By: ").append(tx.createdBy() == null ? "-" : tx.createdBy()).append("\n");
        return toPdf(sb.toString());
    }

    private byte[] toPdf(String text) {
        // Minimal valid PDF with text
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            // Build content stream
            StringBuilder content = new StringBuilder();
            content.append("BT\n/F1 10 Tf\n50 750 Td\n");
            String[] lines = text.split("\n");
            for (int i = 0; i < lines.length; i++) {
                if (i > 0) content.append("0 -12 Td\n");
                content.append("(").append(escapePdf(lines[i])).append(") Tj\n");
            }
            content.append("ET\n");
            byte[] contentBytes = content.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);

            // Assemble PDF
            ByteArrayOutputStream pdf = new ByteArrayOutputStream();
            String header = "%PDF-1.4\n";
            pdf.write(header.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            // Object 1: Catalog
            long o1 = pdf.size();
            String obj1 = "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n";
            pdf.write(obj1.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            // Object 2: Pages
            long o2 = pdf.size();
            String obj2 = "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n";
            pdf.write(obj2.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            // Object 3: Page
            long o3 = pdf.size();
            String obj3 = "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n";
            pdf.write(obj3.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            // Object 4: Font
            long o4 = pdf.size();
            String obj4 = "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n";
            pdf.write(obj4.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            // Object 5: Content stream
            long o5 = pdf.size();
            String streamHeader = "5 0 obj\n<< /Length " + contentBytes.length + " >>\nstream\n";
            pdf.write(streamHeader.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
            pdf.write(contentBytes);
            pdf.write("\nendstream\nendobj\n".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            long xrefPos = pdf.size();
            String xref = "xref\n0 6\n0000000000 65535 f \n";
            xref += String.format("%010d 00000 n \n", o1);
            xref += String.format("%010d 00000 n \n", o2);
            xref += String.format("%010d 00000 n \n", o3);
            xref += String.format("%010d 00000 n \n", o4);
            xref += String.format("%010d 00000 n \n", o5);
            pdf.write(xref.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            String trailer = "trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n" + xrefPos + "\n%%EOF\n";
            pdf.write(trailer.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));

            return pdf.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("PDF generation failed", e);
        }
    }

    private String escapePdf(String s) {
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    // ---- Excel (XLSX) generation using ZipOutputStream ----
    private byte[] buildExcel(List<TransactionResponse> data) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ZipOutputStream zos = new ZipOutputStream(baos);

            // [Content_Types].xml
            zos.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zos.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "<Override PartName=\"/xl/sharedStrings.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml\"/>"
                    + "</Types>").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // _rels/.rels
            zos.putNextEntry(new ZipEntry("_rels/.rels"));
            zos.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // xl/_rels/workbook.xml.rels
            zos.putNextEntry(new ZipEntry("xl/_rels/workbook.xml.rels"));
            zos.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                    + "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings\" Target=\"sharedStrings.xml\"/>"
                    + "</Relationships>").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // xl/workbook.xml
            zos.putNextEntry(new ZipEntry("xl/workbook.xml"));
            zos.write(("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Transactions\" sheetId=\"1\" r:id=\"rId1\"/></sheets>"
                    + "</workbook>").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // Build shared strings
            java.util.List<String> strings = new java.util.ArrayList<>();
            java.util.Map<String, Integer> index = new java.util.HashMap<>();
            java.util.function.Function<String, Integer> getIdx = (s) -> {
                if (index.containsKey(s)) return index.get(s);
                index.put(s, strings.size());
                strings.add(s);
                return strings.size() - 1;
            };

            String[] headers = {"Transaction #", "Type", "Account", "Amount", "Balance After", "Description", "Date"};
            for (String h : headers) getIdx.apply(h);

            StringBuilder sheet = new StringBuilder();
            sheet.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
            sheet.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");

            // header row
            sheet.append("<row r=\"1\">");
            for (int c = 0; c < headers.length; c++) {
                int idx = getIdx.apply(headers[c]);
                sheet.append("<c t=\"s\" r=\"").append(colLetter(c)).append("1\"><v>").append(idx).append("</v></c>");
            }
            sheet.append("</row>");

            int row = 2;
            for (TransactionResponse t : data) {
                sheet.append("<row r=\"").append(row).append("\">");
                String[] vals = {
                        t.transactionNumber(),
                        t.type(),
                        t.accountNumber(),
                        t.amount().toPlainString(),
                        t.balanceAfter().toPlainString(),
                        t.description() == null ? "" : t.description(),
                        t.createdAt() != null ? t.createdAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : ""
                };
                for (int c = 0; c < vals.length; c++) {
                    if (c == 3 || c == 4) {
                        // numeric
                        sheet.append("<c r=\"").append(colLetter(c)).append(row).append("\"><v>").append(vals[c]).append("</v></c>");
                    } else {
                        int idx = getIdx.apply(vals[c]);
                        sheet.append("<c t=\"s\" r=\"").append(colLetter(c)).append(row).append("\"><v>").append(idx).append("</v></c>");
                    }
                }
                sheet.append("</row>");
                row++;
            }
            sheet.append("</sheetData></worksheet>");

            zos.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
            zos.write(sheet.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            // sharedStrings.xml
            StringBuilder ss = new StringBuilder();
            ss.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
            ss.append("<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" count=\"").append(strings.size())
                    .append("\" uniqueCount=\"").append(strings.size()).append("\">");
            for (String s : strings) {
                ss.append("<si><t>").append(escapeXml(s)).append("</t></si>");
            }
            ss.append("</sst>");
            zos.putNextEntry(new ZipEntry("xl/sharedStrings.xml"));
            zos.write(ss.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Excel generation failed", e);
        }
    }

    private String colLetter(int c) {
        StringBuilder sb = new StringBuilder();
        c++;
        while (c > 0) {
            c--;
            sb.insert(0, (char) ('A' + (c % 26)));
            c /= 26;
        }
        return sb.toString();
    }

    private String escapeXml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
