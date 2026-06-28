package com.stockpilot.model;

import com.stockpilot.util.ValidationUtil;
import java.util.Objects;

public class Customer {
    private Integer id;
    private String name;
    private String email;
    private String phone;

    public Customer() {}

    public Customer(Integer id, String name, String email, String phone) {
        this.id = id;
        setName(name);
        setEmail(email);
        setPhone(phone);
    }

    public Customer(String name, String email, String phone) {
        this(null, name, email, phone);
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer name cannot be empty.");
        }
        this.name = name.trim();
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        ValidationUtil.validateEmail(email);
        this.email = email.trim();
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        ValidationUtil.validatePhone(phone);
        this.phone = phone.trim();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Customer customer = (Customer) o;
        return Objects.equals(email, customer.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(email);
    }

    @Override
    public String toString() {
        return String.format("Customer[ID=%s, Name='%s', Email='%s', Phone='%s']",
                id, name, email, phone);
    }
}
