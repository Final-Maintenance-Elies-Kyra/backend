package ca.cegep.incidents.service;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.repository.IncidentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class AssignationTechniciensService {

    private final IncidentRepository incidentRepository;
    private final List<String> techniciensDisponibles;

    public AssignationTechniciensService(
            IncidentRepository incidentRepository,
            @Value("${assignation.techniciens:}") String techniciensConfig) {
        this.incidentRepository = incidentRepository;
        this.techniciensDisponibles = parseTechniciens(techniciensConfig);
    }

    public Optional<String> trouverTechnicienDisponible() {
        if (techniciensDisponibles.isEmpty()) {
            return Optional.empty();
        }

        String selection = null;
        int chargeMinimale = Integer.MAX_VALUE;
        for (String technicien : techniciensDisponibles) {
            int charge = compterIncidentsActifs(technicien);
            if (charge < chargeMinimale) {
                chargeMinimale = charge;
                selection = technicien;
            }
        }
        return Optional.ofNullable(selection);
    }

    private int compterIncidentsActifs(String technicien) {
        return (int) incidentRepository.findAll().stream()
                .filter(incident -> estActif(incident))
                .filter(incident -> technicien.equalsIgnoreCase(normaliser(incident.getTechnicienAssigne())))
                .count();
    }

    private boolean estActif(Incident incident) {
        return "ASSIGNE".equals(incident.getStatut()) || "EN_COURS".equals(incident.getStatut());
    }

    private String normaliser(String nom) {
        return nom == null ? "" : nom.trim();
    }

    private List<String> parseTechniciens(String techniciensConfig) {
        List<String> techniciens = new ArrayList<>();
        if (techniciensConfig == null || techniciensConfig.isBlank()) {
            return techniciens;
        }
        for (String valeur : techniciensConfig.split(",")) {
            String nom = valeur.trim();
            if (!nom.isEmpty() && techniciens.stream().noneMatch(n -> n.equalsIgnoreCase(nom))) {
                techniciens.add(nom);
            }
        }
        techniciens.sort((a, b) -> a.toLowerCase(Locale.ROOT).compareTo(b.toLowerCase(Locale.ROOT)));
        return techniciens;
    }
}
