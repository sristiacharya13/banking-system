package com.example.bank;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryService beneficiaryService;

    public BeneficiaryController(BeneficiaryService beneficiaryService) {
        this.beneficiaryService = beneficiaryService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public BeneficiaryResponse add(@Valid @RequestBody BeneficiaryRequest request, Authentication auth) {
        return beneficiaryService.addBeneficiary(request, auth.getName());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<BeneficiaryResponse> listMyBeneficiaries(Authentication auth) {
        return beneficiaryService.listMyBeneficiaries(auth.getName());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('MANAGER', 'TELLER', 'ADMIN')")
    public List<BeneficiaryResponse> listAllBeneficiaries() {
        return beneficiaryService.listAllBeneficiaries();
    }

    @GetMapping("/pending")
    @PreAuthorize("hasRole('MANAGER')")
    public List<BeneficiaryResponse> listPendingBeneficiaries() {
        return beneficiaryService.listPendingBeneficiaries();
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public BeneficiaryResponse getBeneficiary(@PathVariable Long id, Authentication auth) {
        return beneficiaryService.getBeneficiary(id, auth.getName());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public BeneficiaryResponse updateBeneficiary(@PathVariable Long id, @Valid @RequestBody BeneficiaryRequest request, Authentication auth) {
        return beneficiaryService.updateBeneficiary(id, request, auth.getName());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> deleteBeneficiary(@PathVariable Long id, Authentication auth) {
        beneficiaryService.deleteBeneficiary(id, auth.getName());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    public BeneficiaryResponse approveBeneficiary(@PathVariable Long id, Authentication auth) {
        return beneficiaryService.approveBeneficiary(id, auth.getName());
    }

    @PutMapping("/{id}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    public BeneficiaryResponse rejectBeneficiary(@PathVariable Long id, @RequestBody AccountDecisionRequest request, Authentication auth) {
        return beneficiaryService.rejectBeneficiary(id, auth.getName(), request.rejectionReason());
    }

    @jakarta.validation.constraints.NotNull
    record OtpRequest(@jakarta.validation.constraints.Pattern(regexp = "\\d{6}") String otp) {}

    @PostMapping("/{id}/otp")
    @PreAuthorize("hasRole('CUSTOMER')")
    public BeneficiaryResponse confirmOtp(@PathVariable Long id,
            @Valid @RequestBody OtpRequest request, Authentication auth) {
        return beneficiaryService.confirmOtp(id, request.otp(), auth.getName());
    }

    @PostMapping("/{id}/otp/resend")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> resendOtp(@PathVariable Long id, Authentication auth) {
        beneficiaryService.resendOtp(id, auth.getName());
        return ResponseEntity.noContent().build();
    }
}
