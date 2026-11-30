package util;

import model.IncidentStatus;
import model.RescueIncident;

import java.time.LocalDateTime;

/**
 * One incident row read from the CSV file. The team is kept as an ID here,
 * because the team objects are linked after all files are loaded.
 */
public record IncidentRecord(RescueIncident incident,
                             IncidentStatus savedStatus,
                             String assignedTeamId,
                             LocalDateTime savedUpdate) {
}
