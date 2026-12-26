package lk.nelum.banking.platform.web;

import java.util.regex.Pattern;

final class LogText {

    private static final Pattern LONG_NUMBER = Pattern.compile("(?<=/)\\d{6,}(?=/|$)");
    private static final Pattern UNSAFE = Pattern.compile("[^A-Za-z0-9/_.*-]");

    private LogText() {
    }

    /** Hides account numbers and drops characters that could forge log lines. */
    static String path(String path) {
        String safe = UNSAFE.matcher(LONG_NUMBER.matcher(path).replaceAll("***")).replaceAll("_");
        return safe.length() > 120 ? safe.substring(0, 120) : safe;
    }

    /** First line of our own code in the stack, for example {@code LedgerService.post:58}. */
    static String location(Throwable error) {
        for (StackTraceElement frame : error.getStackTrace()) {
            if (frame.getClassName().startsWith("lk.nelum.") && !frame.getClassName().equals(ApiException.class.getName())) {
                String type = frame.getClassName().substring(frame.getClassName().lastIndexOf('.') + 1);
                return type + "." + frame.getMethodName() + ":" + frame.getLineNumber();
            }
        }
        return "outside our code";
    }
}
