import services.IncidentManager;
import services.PriorityCalculator;
import services.TeamMatcher;
import ui.ConsoleMenu;
import util.FileManager;
import util.InputHelper;

import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class Main {

    private static final String DATA_FOLDER = "data";

    public static void main(String[] args) {
        FileManager fileManager = new FileManager(DATA_FOLDER);
        IncidentManager manager = new IncidentManager(fileManager, new PriorityCalculator(), new TeamMatcher());

        System.out.println("Loading data from the '" + DATA_FOLDER + "' folder...");
        try {
            List<String> warnings = manager.loadData();
            for (String warning : warnings) {
                System.out.println("  WARNING: " + warning);
            }
            System.out.println("Loaded " + manager.getAllIncidents().size() + " incidents and "
                    + manager.getTeams().size() + " teams.");
        } catch (IOException e) {
            System.out.println("FILE READ ERROR: " + e.getMessage() + ". Starting with no data.");
        }
        System.out.println();

        try (Scanner scanner = new Scanner(System.in)) {
            new ConsoleMenu(manager, new InputHelper(scanner)).run();
        } catch (NoSuchElementException e) {
            System.out.println("Input closed. Exiting.");
        }
    }
}
