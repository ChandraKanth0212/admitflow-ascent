
package com.admitflow.auth;

import com.admitflow.institution.Institution;
import com.admitflow.institution.InstitutionRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StaffUserDetailsService implements UserDetailsService {

    private final StaffUserRepository staffUserRepository;
    private final InstitutionRepository institutionRepository;

    public StaffUserDetailsService(
            StaffUserRepository staffUserRepository,
            InstitutionRepository institutionRepository) {
        this.staffUserRepository = staffUserRepository;
        this.institutionRepository = institutionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login)
            throws UsernameNotFoundException {

        String[] parts = login.split("\\|", 2);

        if (parts.length != 2 ||
                parts[0].isBlank() ||
                parts[1].isBlank()) {
            throw new UsernameNotFoundException(
                    "Use institutionCode|email to log in"
            );
        }

        String institutionCode = parts[0].trim();
        String email = parts[1].trim().toLowerCase();

        Institution institution = institutionRepository
                .findByCode(institutionCode)
                .filter(Institution::isActive)
                .orElseThrow(() ->
                        new UsernameNotFoundException("Staff account not found"));

        StaffUser staff = staffUserRepository
                .findByInstitutionIdAndEmail(institution.getId(), email)
                .filter(StaffUser::isActive)
                .orElseThrow(() ->
                        new UsernameNotFoundException("Staff account not found"));

        return User.withUsername(institutionCode + "|" + email)
                .password(staff.getPasswordHash())
                .roles(staff.getRole())
                .build();
    }
}
