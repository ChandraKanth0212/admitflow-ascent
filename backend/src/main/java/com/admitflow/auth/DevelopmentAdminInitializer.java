package com.admitflow.auth;

import com.admitflow.course.Course;
import com.admitflow.course.CourseRepository;
import com.admitflow.institution.Institution;
import com.admitflow.institution.InstitutionRepository;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration
@Profile("dev")
@ConditionalOnProperty(
        prefix = "admitflow.bootstrap-admin",
        name = "enabled",
        havingValue = "true"
)
public class DevelopmentAdminInitializer {

    @Bean
    CommandLineRunner bootstrapDevelopmentAdmin(
            Environment environment,
            InstitutionRepository institutionRepository,
            StaffUserRepository staffUserRepository,
            CourseRepository courseRepository,
            PasswordEncoder passwordEncoder) {

        return args -> {

            String institutionCode = required(
                    environment, "DEV_ADMIN_INSTITUTION_CODE"
            ).trim().toUpperCase(Locale.ROOT);

            String institutionName = required(
                    environment, "DEV_ADMIN_INSTITUTION_NAME"
            ).trim();

            String fullName = required(
                    environment, "DEV_ADMIN_FULL_NAME"
            ).trim();

            String email = required(
                    environment, "DEV_ADMIN_EMAIL"
            ).trim().toLowerCase(Locale.ROOT);

            String password = required(
                    environment, "DEV_ADMIN_PASSWORD"
            );

            String courseCode = required(
                    environment, "DEV_COURSE_CODE"
            ).trim().toUpperCase(Locale.ROOT);

            String courseName = required(
                    environment, "DEV_COURSE_NAME"
            ).trim();

            if (password.length() < 16) {
                throw new IllegalStateException(
                        "Development administrator password must contain "
                                + "at least 16 characters."
                );
            }

            // Create institution if it does not exist.
            Institution institution = institutionRepository
                    .findByCode(institutionCode)
                    .orElseGet(() -> institutionRepository.save(
                            new Institution(institutionName, institutionCode)
                    ));

            if (!institution.isActive()) {
                throw new IllegalStateException(
                        "Development institution is inactive."
                );
            }

            // Create one development course if it does not exist.
            Course course = courseRepository
                    .findByInstitutionIdAndCode(
                            institution.getId(), courseCode
                    )
                    .orElseGet(() -> courseRepository.save(
        new Course(institution, courseName, courseCode)
));

            if (!course.isActive()) {
                throw new IllegalStateException(
                        "Development course is inactive."
                );
            }

            System.out.println(
                    "Development course verified: " + course.getCode()
            );

            // Preserve an existing administrator account.
            var existingStaff = staffUserRepository
                    .findByInstitutionIdAndEmail(
                            institution.getId(), email
                    );

            if (existingStaff.isPresent()) {

                if (!existingStaff.get().isActive()) {
                    throw new IllegalStateException(
                            "Development administrator account is inactive."
                    );
                }

                System.out.println(
                        "Development administrator already exists. "
                                + "Existing account preserved."
                );

                return;
            }

            // Create development administrator.
            StaffUser staff = new StaffUser();

            staff.setInstitution(institution);
            staff.setFullName(fullName);
            staff.setEmail(email);
            staff.setPasswordHash(passwordEncoder.encode(password));
            staff.setRole("ADMIN");
            staff.setActive(true);

            staffUserRepository.save(staff);

            System.out.println(
                    "Development administrator created successfully."
            );
        };
    }

    private static String required(
            Environment environment,
            String key) {

        String value = environment.getProperty(key);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing required development environment variable: "
                            + key
            );
        }

        return value;
    }
}