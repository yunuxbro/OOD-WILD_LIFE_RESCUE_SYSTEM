package util;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * Reads and validates console input. Every method keeps asking until the input is valid,
 * so the rest of the program only ever receives correct values.
 */
public class InputHelper {

    private final Scanner scanner;

    public InputHelper(Scanner scanner) {
        this.scanner = scanner;
    }

    public String readLine(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            throw new NoSuchElementException("Input ended");
        }
        return scanner.nextLine().trim();
    }

    public String readText(String prompt) {
        while (true) {
            String value = readLine(prompt);
            if (!value.isEmpty()) {
                return value;
            }
            System.out.println("  This field cannot be empty. Please try again.");
        }
    }

    public int readInt(String prompt, int min, int max) {
        while (true) {
            String value = readLine(prompt);
            try {
                int number = Integer.parseInt(value);
                if (number >= min && number <= max) {
                    return number;
                }
                System.out.println("  Please enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("  '" + value + "' is not a whole number. Please try again.");
            }
        }
    }

    public boolean readYesNo(String prompt) {
        while (true) {
            String value = readLine(prompt + " (Y/N): ").toUpperCase();
            if (value.equals("Y") || value.equals("YES")) {
                return true;
            }
            if (value.equals("N") || value.equals("NO")) {
                return false;
            }
            System.out.println("  Please enter Y or N.");
        }
    }

    /**
     * Shows the enum values as a numbered list and accepts either the number or the name.
     */
    public <E extends Enum<E>> E readEnum(String prompt, Class<E> type) {
        E[] values = type.getEnumConstants();
        printOptions(values);
        while (true) {
            String value = readLine(prompt);
            E choice = parseEnum(type, value);
            if (choice != null) {
                return choice;
            }
            System.out.println("  Invalid choice. Enter a number from 1 to " + values.length + ".");
        }
    }

    /**
     * Like readEnum, but an empty answer means "no choice" and returns null.
     */
    public <E extends Enum<E>> E readOptionalEnum(String prompt, Class<E> type) {
        E[] values = type.getEnumConstants();
        printOptions(values);
        while (true) {
            String value = readLine(prompt);
            if (value.isEmpty()) {
                return null;
            }
            E choice = parseEnum(type, value);
            if (choice != null) {
                return choice;
            }
            System.out.println("  Invalid choice. Enter a number from 1 to " + values.length + ", or leave empty.");
        }
    }

    /**
     * Reads several enum values separated by commas, e.g. "1,3" or "LADDER, NET".
     */
    public <E extends Enum<E>> List<E> readEnumList(String prompt, Class<E> type, boolean allowEmpty) {
        E[] values = type.getEnumConstants();
        printOptions(values);
        while (true) {
            String value = readLine(prompt);
            if (value.isEmpty()) {
                if (allowEmpty) {
                    return new ArrayList<>();
                }
                System.out.println("  Please choose at least one.");
                continue;
            }
            List<E> chosen = new ArrayList<>();
            boolean valid = true;
            for (String part : value.split(",")) {
                E choice = parseEnum(type, part.trim());
                if (choice == null) {
                    System.out.println("  '" + part.trim() + "' is not a valid choice.");
                    valid = false;
                    break;
                }
                if (!chosen.contains(choice)) {
                    chosen.add(choice);
                }
            }
            if (valid) {
                return chosen;
            }
        }
    }

    /**
     * Reads a comma separated list of names, e.g. team members.
     */
    public List<String> readTextList(String prompt) {
        while (true) {
            List<String> items = new ArrayList<>();
            for (String part : readLine(prompt).split(",")) {
                if (!part.isBlank()) {
                    items.add(part.trim());
                }
            }
            if (!items.isEmpty()) {
                return items;
            }
            System.out.println("  Please enter at least one name.");
        }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        E[] values = type.getEnumConstants();
        try {
            int index = Integer.parseInt(value);
            return index >= 1 && index <= values.length ? values[index - 1] : null;
        } catch (NumberFormatException e) {
            for (E option : values) {
                if (option.name().equalsIgnoreCase(value.replace(' ', '_'))) {
                    return option;
                }
            }
            return null;
        }
    }

    private <E extends Enum<E>> void printOptions(E[] values) {
        StringBuilder sb = new StringBuilder("  ");
        for (int i = 0; i < values.length; i++) {
            sb.append(i + 1).append(") ").append(values[i]).append("   ");
            if ((i + 1) % 4 == 0 && i + 1 < values.length) {
                sb.append("\n  ");
            }
        }
        System.out.println(sb);
    }
}
