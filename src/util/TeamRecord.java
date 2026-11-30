package util;

import model.RescueTeam;
import model.TeamStatus;

/**
 * One team row read from the CSV file, with the status that was saved for it.
 */
public record TeamRecord(RescueTeam team, TeamStatus savedStatus) {
}
