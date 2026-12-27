package lk.nelum.banking.customer.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lk.nelum.banking.customer.converter.PiiConverters;

@Entity
@Table(name = "customers")
public class Customer {

    public enum KycStatus { PENDING, VERIFIED, REJECTED }

    @Id
    private UUID id;
    @Column(name = "full_name_enc")
    @Convert(converter = PiiConverters.FullName.class)
    private String fullName;
    @Column(name = "nic_enc")
    @Convert(converter = PiiConverters.Nic.class)
    private String nic;
    @Column(name = "nic_bidx")
    private String nicIndex;
    @Column(name = "email_enc")
    @Convert(converter = PiiConverters.Email.class)
    private String email;
    @Column(name = "phone_enc")
    @Convert(converter = PiiConverters.Phone.class)
    private String phone;
    @Column(name = "address_enc")
    @Convert(converter = PiiConverters.Address.class)
    private String address;
    @Enumerated(EnumType.STRING)
    private KycStatus kycStatus;
    private Instant createdAt;
    private Instant updatedAt;
    @Version
    private Long version;

    protected Customer() {
    }

    public Customer(UUID id, String fullName, String nic, String nicIndex, String email, String phone, String address,
            KycStatus kycStatus, Instant now) {
        this.id = id;
        this.fullName = fullName;
        this.nic = nic;
        this.nicIndex = nicIndex;
        this.email = email;
        this.phone = phone;
        this.address = address;
        this.kycStatus = kycStatus;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void changeAddress(String newAddress, Instant now) {
        this.address = newAddress;
        this.updatedAt = now;
    }

    public String getFullName() {
        return fullName;
    }

    public String getNic() {
        return nic;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public KycStatus getKycStatus() {
        return kycStatus;
    }
}
