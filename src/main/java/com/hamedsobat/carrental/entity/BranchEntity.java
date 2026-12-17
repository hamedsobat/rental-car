package com.hamedsobat.carrental.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "branches")
public class BranchEntity {
    @Id
    private UUID id;
    @Column(nullable = false, length = 100)
    private String name;
    @Column(nullable = false, length = 80)
    private String city;
    @Column(nullable = false, length = 200)
    private String address;
    @Column(name = "time_zone", nullable = false, length = 60)
    private String timeZone;

    protected BranchEntity() { }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getCity() { return city; }
    public String getAddress() { return address; }
    public String getTimeZone() { return timeZone; }
}
