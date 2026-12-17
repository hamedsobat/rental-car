package com.hamedsobat.carrental.entity;

import com.hamedsobat.carrental.domain.CarType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "car_categories")
public class CarCategoryEntity {
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "car_type", length = 10)
    private CarType carType;
    @Column(nullable = false, length = 80)
    private String name;
    @Column(nullable = false, length = 160)
    private String tagline;
    @Column(nullable = false, length = 500)
    private String description;
    @Column(nullable = false)
    private int seats;
    @Column(nullable = false)
    private int bags;
    @Column(nullable = false, length = 30)
    private String transmission;
    @Column(nullable = false, length = 30)
    private String fuel;

    protected CarCategoryEntity() { }

    public CarType getCarType() { return carType; }
    public String getName() { return name; }
    public String getTagline() { return tagline; }
    public String getDescription() { return description; }
    public int getSeats() { return seats; }
    public int getBags() { return bags; }
    public String getTransmission() { return transmission; }
    public String getFuel() { return fuel; }
}
