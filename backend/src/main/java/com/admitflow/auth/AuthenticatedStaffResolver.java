package com.admitflow.auth;

import com.admitflow.institution.Institution;
import com.admitflow.institution.InstitutionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;

@Service
public class AuthenticatedStaffResolver {

    private final StaffUserRepository staffUserRepository;
    private final InstitutionRepository institutionRepository;

    public AuthenticatedStaffResolver(
            StaffUserRepository staffUserRepository,
            InstitutionRepository institutionRepository) {

        this.staffUserRepository = staffUserRepository;
        this.institutionRepository = institutionRepository;
    }

    public record StaffContext(
            Long staffUserId,
            Long institutionId,
            String institutionCode
    ) {}

    @Transactional(readOnly = true)
    public StaffContext resolve(Authentication authentication) {

        // Check whether the user is authenticated.
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authentication required"
            );
        }

        // Expected identity format: institutionCode|email
        String[] parts = authentication.getName().split("\\|", 2);

        if (parts.length != 2
                || parts[0].isBlank()
                || parts[1].isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid staff identity"
            );
        }

        String institutionCode = parts[0].trim();
        String email = parts[1].trim().toLowerCase(Locale.ROOT);

        // Find the active institution.
        Institution institution = institutionRepository
                .findByCode(institutionCode)
                .filter(Institution::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid staff identity"
                ));

        // Find the active staff account within that institution.
        StaffUser staff = staffUserRepository
                .findByInstitutionIdAndEmail(
                        institution.getId(),
                        email
                )
                .filter(StaffUser::isActive)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Invalid staff identity"
                ));

        // Return the authenticated staff and tenant context.
        return new StaffContext(
                staff.getId(),
                institution.getId(),
                institution.getCode()
        );
    }
}