package util;

import exception.InvalidCsvDataException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileManagerTest {

    @TempDir
    Path dataFolder;

    @Test
    @DisplayName("TC47 Fields with commas are quoted and read back correctly")
    void quotedFieldsRoundTrip() {
        String location = "No 5, \"Lake\" Road";
        String line = "INC-001," + FileManager.escape(location) + ",x";
        assertEquals(List.of("INC-001", location, "x"), FileManager.splitLine(line));
    }

    @Test
    @DisplayName("TC48 Missing CSV files are created with a header")
    void missingFilesAreCreated() throws Exception {
        FileManager fileManager = new FileManager(dataFolder.toString());
        List<String> warnings = new ArrayList<>();
        assertTrue(fileManager.loadTeams(warnings).isEmpty());
        assertEquals(FileManager.TEAM_HEADER, Files.readAllLines(dataFolder.resolve("teams.csv")).get(0));
    }

    @Test
    @DisplayName("TC49 Invalid CSV rows are skipped with a warning and the file is backed up")
    void invalidRowsSkipped() throws Exception {
        Files.write(dataFolder.resolve("teams.csv"), List.of(
                FileManager.TEAM_HEADER,
                "T01,Kasun,BIRD,BIRD_HANDLING,LADDER,2,AVAILABLE,0",
                "T02,Nimal,FISH,CLIMBING,LADDER,2,AVAILABLE,0",
                "T03,Amal,BIRD,CLIMBING,LADDER,not-a-number,AVAILABLE,0",
                "T04,too,few,columns"));
        FileManager fileManager = new FileManager(dataFolder.toString());
        List<String> warnings = new ArrayList<>();

        List<TeamRecord> teams = fileManager.loadTeams(warnings);

        assertEquals(1, teams.size());
        assertEquals("T01", teams.get(0).team().getTeamId());
        assertEquals(4, warnings.size()); // 3 bad rows + backup message
        assertTrue(Files.exists(dataFolder.resolve("teams.csv.bak")));
    }

    @Test
    @DisplayName("TC50 An incident row with an invalid animal type throws InvalidCsvDataException")
    void invalidIncidentRow() {
        FileManager fileManager = new FileManager(dataFolder.toString());
        String row = "INC-001,Fish,INJURED,Lake,2,1,No,,077,0,,PENDING_ASSIGNMENT,,2026-11-20T09:15:00";
        InvalidCsvDataException e = assertThrows(InvalidCsvDataException.class,
                () -> fileManager.parseIncident(row, 2));
        assertTrue(e.getMessage().contains("line 2"));
    }
}
