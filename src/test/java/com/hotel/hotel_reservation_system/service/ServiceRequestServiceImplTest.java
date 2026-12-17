package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.service_request.CreateServiceRequest;
import com.hotel.hotel_reservation_system.dto.response.service_request.ServiceRequestResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ServiceRequestMapper;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ServiceRequest;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ServiceRequestRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.ServiceRequestServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceRequestServiceImplTest {

    @Mock
    private ServiceRequestRepository serviceRequestRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ServiceRequestMapper serviceRequestMapper;

    @InjectMocks
    private ServiceRequestServiceImpl serviceRequestService;

    @Test
    void createMyRequestNormalizesCategoryAndSetsRequestedStatus() {
        CreateServiceRequest request = createRequest();
        ServiceRequestResponse expected = ServiceRequestResponse.builder().id(1L).build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findById(100L)).thenReturn(Optional.of(reservation(7L)));
        when(serviceRequestRepository.save(any(ServiceRequest.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(serviceRequestMapper.toResponse(any(ServiceRequest.class))).thenReturn(expected);

        assertSame(expected, serviceRequestService.createMyRequest(request));

        ArgumentCaptor<ServiceRequest> captor = ArgumentCaptor.forClass(ServiceRequest.class);
        verifySave(captor);
        assertEquals("EXTRA_TOWELS", captor.getValue().getCategory());
        assertEquals(ServiceRequestStatus.REQUESTED, captor.getValue().getStatus());
        assertEquals(7L, captor.getValue().getCustomer().getId());
    }

    @Test
    void createMyRequestRejectsAnotherCustomersReservation() {
        CreateServiceRequest request = createRequest();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findById(100L)).thenReturn(Optional.of(reservation(99L)));

        assertThrows(ResourceNotFoundException.class, () -> serviceRequestService.createMyRequest(request));
    }

    @Test
    void createMyRequestRejectsUnsupportedCategory() {
        CreateServiceRequest request = createRequest();
        request.setReservationId(null);
        request.setCategory("UNKNOWN");

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));

        assertThrows(BadRequestException.class, () -> serviceRequestService.createMyRequest(request));
    }

    private void verifySave(ArgumentCaptor<ServiceRequest> captor) {
        verify(serviceRequestRepository).save(captor.capture());
    }

    private CreateServiceRequest createRequest() {
        CreateServiceRequest request = new CreateServiceRequest();
        request.setReservationId(100L);
        request.setCategory("extra towels");
        request.setTitle("More towels");
        request.setDescription("Please bring two extra towels");
        return request;
    }

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setEmail("customer@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }

    private Reservation reservation(Long customerId) {
        User owner = new User();
        owner.setId(customerId);

        Reservation reservation = new Reservation();
        reservation.setId(100L);
        reservation.setBookingReference("RS-TEST");
        reservation.setCustomer(owner);
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        reservation.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        reservation.setTotalAmount(new BigDecimal("220.00"));
        return reservation;
    }

}
