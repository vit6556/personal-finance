package finance.cli;

import java.util.ArrayList;
import java.util.List;

public final class CommandParser {
    public ParseResult parse(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char symbol = line.charAt(i);
            if (symbol == '"') {
                if (inQuotes) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    inQuotes = false;
                } else if (current.length() > 0) {
                    return ParseResult.error("Кавычка должна открывать отдельный аргумент. "
                            + "Пример: expense \"Коммунальные услуги\" 3000");
                } else {
                    inQuotes = true;
                }

                continue;
            }

            if (!inQuotes && Character.isWhitespace(symbol)) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }

                continue;
            }

            current.append(symbol);
        }

        if (inQuotes) {
            return ParseResult.error("Незакрытая кавычка. Пример: expense \"Коммунальные услуги\" 3000");
        }

        if (current.length() > 0) {
            tokens.add(current.toString());
        }

        if (tokens.isEmpty()) {
            return ParseResult.error("Пустая команда. Введите help.");
        }

        return ParseResult.ok(tokens);
    }
}
