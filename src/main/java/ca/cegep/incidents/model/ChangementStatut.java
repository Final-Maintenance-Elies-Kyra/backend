package ca.cegep.incidents.model;

import java.time.LocalDateTime;

public record ChangementStatut(String ancienStatut, String nouveauStatut, LocalDateTime date) {
}