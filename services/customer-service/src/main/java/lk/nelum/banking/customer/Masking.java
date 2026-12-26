package lk.nelum.banking.customer;

/** Full identifiers never leave the service; people only need enough to recognise their own. */
final class Masking {

    private Masking() {
    }

    static String keepLast(String value, int visible) {
        int hidden = Math.max(0, value.length() - visible);
        return "•".repeat(hidden) + value.substring(hidden);
    }

    static String email(String email) {
        int at = email.indexOf('@');
        return at < 1 ? "•••" : email.charAt(0) + "•••" + email.substring(at);
    }
}
