package com.hotel.hotel_reservation_system.security;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.User;

import lombok.Getter;

@Getter 
public class CustomUserDetails implements UserDetails {
    private final Long id;
    private final String email;
    private final String passwordHash;
    private final UserRole role;
    private final StaffDuty duty;
    private final boolean active;
    private final boolean emailVerified;

    public CustomUserDetails(User user){
        this.id = user.getId();
        this.email = user.getEmail();
        this.passwordHash = user.getPasswordHash();
        this.role = user.getRole();
        this.duty = user.getStaffDuty();
        this.active = user.isActive();
        this.emailVerified = user.isEmailVerified();
    }
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (role == UserRole.STAFF && duty != null) {
            return List.of(
                    new SimpleGrantedAuthority("ROLE_" + role.name()),
                    new SimpleGrantedAuthority("DUTY_" + duty.name()));
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }
    @Override
    public  String getPassword(){
        return passwordHash;
    }
    @Override
    public String getUsername(){
        return email;
    }
    @Override
    public boolean isAccountNonExpired()
    {return true;}
    @Override
    public  boolean isAccountNonLocked(){
        return active;
    }
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }
    @Override
    public boolean isEnabled(){
        return active;
    }
    

}
