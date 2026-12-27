package lk.nelum.banking.customer.dto;

import lk.nelum.banking.customer.model.Customer;
import lk.nelum.banking.customer.util.Masking;

public record ProfileResponse(String fullName, String nic, String email, String phone, String address,
        Customer.KycStatus kycStatus) {

    public static ProfileResponse of(Customer c) {
        return new ProfileResponse(c.getFullName(), Masking.keepLast(c.getNic(), 4), Masking.email(c.getEmail()),
                Masking.keepLast(c.getPhone(), 3), c.getAddress(), c.getKycStatus());
    }
}
