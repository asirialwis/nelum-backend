package lk.nelum.banking.customer;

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

    Customer(UUID id, String fullName, String nic, String nicIndex, String email, String phone, String address,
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

    void changeAddress(String newAddress, Instant now) {
        this.address = newAddress;
        this.updatedAt = now;
    }

    String getFullName() {
        return fullName;
    }

    String getNic() {
        return nic;
    }

    String getEmail() {
        return email;
    }

    String getPhone() {
        return phone;
    }

    String getAddress() {
        return address;
    }

    KycStatus getKycStatus() {
        return kycStatus;
    }
}
