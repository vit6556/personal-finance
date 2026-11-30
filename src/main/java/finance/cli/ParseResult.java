package finance.cli;

import java.util.List;

public final class ParseResult {
    private final List<String> tokens;
    private final String error;

    private ParseResult(List<String> tokens, String error) {
        this.tokens = tokens;
        this.error = error;
    }

    public static ParseResult ok(List<String> tokens) {
        return new ParseResult(List.copyOf(tokens), null);
    }

    public static ParseResult error(String error) {
        return new ParseResult(List.of(), error);
    }

    public boolean isError() {
        return error != null;
    }

    public List<String> tokens() {
        return tokens;
    }

    public String error() {
        return error;
    }
}
