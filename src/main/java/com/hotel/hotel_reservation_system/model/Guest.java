
package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "guests",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_guests_user_id",
            columnNames = "user_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Guest extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "email", length = 150)
    private String email;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "identity_type", length = 50)
    private String identityType;

    @Column(name = "identity_number", length = 100)
    private String identityNumber;

    @Column(name = "nationality", length = 100)
    private String nationality;
}
