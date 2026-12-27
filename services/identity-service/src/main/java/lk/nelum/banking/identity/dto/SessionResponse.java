package lk.nelum.banking.identity.dto;

public record SessionResponse(String accessToken, String refreshToken, long expiresIn) {
}
