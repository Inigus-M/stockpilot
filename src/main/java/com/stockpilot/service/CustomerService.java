package com.stockpilot.service;

import com.stockpilot.model.Customer;
import com.stockpilot.repository.CustomerRepository;
import java.util.List;
import java.util.Optional;

public class CustomerService {
    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    public Customer createCustomer(Customer customer) {
        // Validate unique email
        Optional<Customer> existing = customerRepository.findByEmail(customer.getEmail());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("Customer with email '" + customer.getEmail() + "' already exists.");
        }
        return customerRepository.save(customer);
    }

    public Customer getCustomerById(Integer id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer with ID " + id + " not found."));
    }

    public Customer getCustomerByEmail(String email) {
        return customerRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Customer with email '" + email + "' not found."));
    }

    public List<Customer> getAllCustomers() {
        return customerRepository.findAll();
    }

    public void updateCustomer(Customer customer) {
        getCustomerById(customer.getId());
        customerRepository.update(customer);
    }

    public void deleteCustomer(Integer id) {
        getCustomerById(id);
        customerRepository.deleteById(id);
    }
}
