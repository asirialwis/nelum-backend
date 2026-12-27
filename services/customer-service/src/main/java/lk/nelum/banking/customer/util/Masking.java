package lk.nelum.banking.customer.util;

/** Full identifiers never leave the service; people only need enough to recognise their own. */
public final class Masking {

    private Masking() {
    }

    public static String keepLast(String value, int visible) {
        int hidden = Math.max(0, value.length() - visible);
        return "•".repeat(hidden) + value.substring(hidden);
    }

    public static String email(String email) {
        int at = email.indexOf('@');
        return at < 1 ? "•••" : email.charAt(0) + "•••" + email.substring(at);
    }
}
