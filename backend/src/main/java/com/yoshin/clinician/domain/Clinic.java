package com.yoshin.clinician.domain;

import com.yoshin.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "clinic")
public class Clinic extends BaseEntity {

    @Column(nullable = false)
    private String name;

    private String address;

    protected Clinic() {}

    public Clinic(String name, String address) {
        this.name = name;
        this.address = address;
    }

    public String getName() { return name; }
    public String getAddress() { return address; }
    public void setName(String name) { this.name = name; }
    public void setAddress(String address) { this.address = address; }
}
