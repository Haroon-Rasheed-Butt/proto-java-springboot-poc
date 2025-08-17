package com.microservice.poc.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import lombok.Data;
import java.util.List;

@Entity
@Data
public class User {
    @Id
    private Integer id;
    
    private String name;
    
    @Column(unique = true)
    private String email;
    
    @Embedded
    private Address address;
    
    private List<String> roles;
}