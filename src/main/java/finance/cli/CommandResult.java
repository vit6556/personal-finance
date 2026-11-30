package finance.cli;

public final class CommandResult {
    private final String text;
    private final boolean exit;

    private CommandResult(String text, boolean exit) {
        this.text = text;
        this.exit = exit;
    }

    public static CommandResult message(String text) {
        return new CommandResult(text, false);
    }

    public static CommandResult exit(String text) {
        return new CommandResult(text, true);
    }

    public String text() {
        return text;
    }

    public boolean exit() {
        return exit;
    }
}
