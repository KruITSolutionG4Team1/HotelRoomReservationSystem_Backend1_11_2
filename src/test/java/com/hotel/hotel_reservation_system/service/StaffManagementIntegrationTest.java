package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.auth.LoginRequest;
import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffRequest;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.exception.UnauthorizedException;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.datasource.driver-class-name=org.postgresql.Driver"
})
class StaffManagementIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_staff_mgmt_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private UserService userService;
    @Autowired
    private AuthService authService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void clearSecurityContext() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, payments, reservations, cleaning_tasks, refresh_tokens,
                                   password_reset_tokens, email_outbox, rooms, room_types, users
                restart identity cascade
                """);
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminCreatesAndFiltersStaff() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);

        UserResponse frontDesk = userService.createStaff(staffRequest("Desk One", StaffDuty.FRONT_DESK));
        userService.createStaff(staffRequest("Keeper One", StaffDuty.HOUSEKEEPING));
        user("customer", UserRole.CUSTOMER, null);

        var all = userService.getStaff(null, null, null, null, page());
        assertThat(all.getItems()).extracting(UserResponse::getId)
                .contains(frontDesk.getId())
                .doesNotContain(userRepository.findByEmailIgnoreCase("customer-x@example.com").map(User::getId).orElse(-1L));
        assertThat(all.getItems()).noneMatch(u -> u.getRole() == UserRole.CUSTOMER);

        var deskOnly = userService.getStaff(null, StaffDuty.FRONT_DESK, null, null, page());
        assertThat(deskOnly.getItems()).extracting(UserResponse::getStaffDuty)
                .containsOnly(StaffDuty.FRONT_DESK);

        var bySearch = userService.getStaff(null, null, null, "Keeper", page());
        assertThat(bySearch.getItems()).extracting(UserResponse::getFullName).containsExactly("Keeper One");

        var activeOnly = userService.getStaff(null, null, true, null, page());
        assertThat(activeOnly.getItems()).allMatch(UserResponse::isActive);
    }

    @Test
    void createStaffRequiresDutyForStaffRole() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);

        CreateStaffRequest request = staffRequest("No Duty", null);
        assertThatThrownBy(() -> userService.createStaff(request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("staffDuty");
    }

    @Test
    void updateStaffInfoAndDuty() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);
        UserResponse staff = userService.createStaff(staffRequest("Original Name", StaffDuty.FRONT_DESK));

        UpdateStaffRequest update = new UpdateStaffRequest();
        update.setFullName("Renamed Staff");
        update.setPhone("+85599887766");
        update.setStaffDuty(StaffDuty.HOUSEKEEPING);

        UserResponse updated = userService.updateStaff(staff.getId(), update);

        assertThat(updated.getFullName()).isEqualTo("Renamed Staff");
        assertThat(updated.getPhone()).isEqualTo("+85599887766");
        assertThat(updated.getStaffDuty()).isEqualTo(StaffDuty.HOUSEKEEPING);

        UserResponse fetched = userService.getStaffById(staff.getId());
        assertThat(fetched.getFullName()).isEqualTo("Renamed Staff");
        assertThat(fetched.getStaffDuty()).isEqualTo(StaffDuty.HOUSEKEEPING);
    }

    @Test
    void dutyOnlyAllowedForStaffAccounts() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);
        UserResponse adminAccount = userService.createStaff(adminRequest("Second Admin"));

        UpdateStaffRequest update = new UpdateStaffRequest();
        update.setStaffDuty(StaffDuty.FRONT_DESK);

        assertThatThrownBy(() -> userService.updateStaff(adminAccount.getId(), update))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("STAFF");
    }

    @Test
    void deactivateAndReactivateStaffBlocksLogin() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);
        UserResponse staff = userService.createStaff(staffRequest("Login Staff", StaffDuty.FRONT_DESK));

        LoginRequest login = new LoginRequest();
        login.setEmail(staff.getEmail());
        login.setPassword("StaffPass!1");
        assertThat(authService.login(login)).isNotNull();

        UpdateStaffActiveRequest deactivate = new UpdateStaffActiveRequest();
        deactivate.setActive(false);
        UserResponse deactivated = userService.updateStaffActive(staff.getId(), deactivate);
        assertThat(deactivated.isActive()).isFalse();

        assertThatThrownBy(() -> authService.login(login))
                .isInstanceOf(UnauthorizedException.class);

        UpdateStaffActiveRequest activate = new UpdateStaffActiveRequest();
        activate.setActive(true);
        UserResponse activated = userService.updateStaffActive(staff.getId(), activate);
        assertThat(activated.isActive()).isTrue();
        assertThat(authService.login(login)).isNotNull();
    }

    @Test
    void cannotDeactivateOwnAccount() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);

        UpdateStaffActiveRequest deactivate = new UpdateStaffActiveRequest();
        deactivate.setActive(false);

        assertThatThrownBy(() -> userService.updateStaffActive(admin.getId(), deactivate))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("your own account");
    }

    @Test
    void lastActiveAdminCannotBeDeactivated() {
        User soleAdmin = user("sole-admin", UserRole.ADMIN, null);
        User staff = user("staff-actor", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User target = user("target-admin", UserRole.ADMIN, null);
        // target is the only ACTIVE admin; actor is staff (service-level call)
        deactivateDirectly(soleAdmin.getId());
        authenticate(staff);

        UpdateStaffActiveRequest deactivate = new UpdateStaffActiveRequest();
        deactivate.setActive(false);

        assertThatThrownBy(() -> userService.updateStaffActive(target.getId(), deactivate))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("last active admin");
    }

    @Test
    void passwordResetEmailSentForStaff() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);
        UserResponse staff = userService.createStaff(staffRequest("Reset Staff", StaffDuty.HOUSEKEEPING));

        userService.requestStaffPasswordReset(staff.getId());

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM email_outbox WHERE lower(recipient_email) = ?",
                Integer.class, staff.getEmail().toLowerCase());
        assertThat(count).isGreaterThan(0);
    }

    @Test
    void customerAccountsHiddenFromStaffEndpoints() {
        User admin = user("admin", UserRole.ADMIN, null);
        authenticate(admin);
        User customer = user("customer", UserRole.CUSTOMER, null);

        assertThatThrownBy(() -> userService.getStaffById(customer.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> userService.updateStaff(customer.getId(), new UpdateStaffRequest()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> userService.requestStaffPasswordReset(customer.getId()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private void deactivateDirectly(Long userId) {
        User user = userRepository.findById(userId).orElseThrow();
        user.setActive(false);
        userRepository.save(user);
    }

    private org.springframework.data.domain.Pageable page() {
        return org.springframework.data.domain.PageRequest.of(0, 50);
    }

    private CreateStaffRequest staffRequest(String fullName, StaffDuty duty) {
        CreateStaffRequest request = new CreateStaffRequest();
        request.setFullName(fullName);
        request.setEmail(fullName.toLowerCase().replace(' ', '.') + "-" + UUID.randomUUID() + "@example.com");
        request.setPhone("+85512345678");
        request.setPassword("StaffPass!1");
        request.setRole(UserRole.STAFF);
        request.setStaffDuty(duty);
        return request;
    }

    private CreateStaffRequest adminRequest(String fullName) {
        CreateStaffRequest request = staffRequest(fullName, null);
        request.setRole(UserRole.ADMIN);
        return request;
    }

    private void authenticate(User user) {
        CustomUserDetails principal = new CustomUserDetails(user);
        List<SimpleGrantedAuthority> authorities = new java.util.ArrayList<>(List.of(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
        ));
        if (user.getStaffDuty() != null) {
            authorities.add(new SimpleGrantedAuthority("DUTY_" + user.getStaffDuty().name()));
        }
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private User user(String prefix, UserRole role, StaffDuty duty) {
        User user = new User();
        user.setFullName(prefix);
        user.setEmail(prefix + "-x@example.com");
        user.setPhone("+85512345678");
        user.setPasswordHash("encoded");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setActive(true);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }
}
