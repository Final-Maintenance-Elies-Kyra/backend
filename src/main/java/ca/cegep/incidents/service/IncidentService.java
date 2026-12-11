package ca.cegep.incidents.service;

import ca.cegep.incidents.exception.RessourceIntrouvableException;
import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.PosteRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import ca.cegep.incidents.model.ChangementStatut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Logique métier des incidents. */
@Service
public class IncidentService {

    private static final int FACTEUR_HAUTE = 2;
    private static final int PLAFOND_HAUTE_HEURES = 4;
    private static final int PLAFOND_MOYENNE_HEURES = 24;
    private static final int DIVISEUR_BASSE = 2;
    private static final int PLAFOND_BASSE_HEURES = 72;

    private final IncidentRepository repository;
    private final AssignationTechniciensService assignationTechniciensService;
    private final PosteRepository posteRepository;
    private final Map<Long, List<ChangementStatut>> historiques = new HashMap<>();

    public IncidentService(IncidentRepository repository,
            AssignationTechniciensService assignationTechniciensService,
            PosteRepository posteRepository) {
        this.repository = repository;
        this.assignationTechniciensService = assignationTechniciensService;
        this.posteRepository = posteRepository;
    }

    private void enregistrerChangement(Long id, String ancienStatut, String nouveauStatut) {
        historiques.computeIfAbsent(id, cle -> new ArrayList<>())
                .add(new ChangementStatut(ancienStatut, nouveauStatut, LocalDateTime.now()));
    }

    public List<Incident> lister() {
        return repository.findAll();
    }

    public Incident trouver(Long id) {
        return repository.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Incident", id));
    }

    public Incident creer(String description, String priorite, Long posteId, String technicienAssigne) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La description est obligatoire");
        }
        if (priorite == null || priorite.isBlank()) {
            throw new IllegalArgumentException("La priorité est obligatoire");
        }
        if (posteId == null) {
            throw new IllegalArgumentException("Le posteId est obligatoire");
        }
        posteRepository.findById(posteId).orElseThrow(() -> new RessourceIntrouvableException("Poste", posteId));
        String technicienAuto = assignationTechniciensService.trouverTechnicienDisponible().orElse(null);
        String statut = technicienAuto == null ? "OUVERT" : "ASSIGNE";
        Incident incident = new Incident(null, description, priorite, statut, posteId,
                LocalDateTime.now(), technicienAuto);
        return repository.save(incident);
    }

    public Incident modifier(Long id, String description, String priorite, Long posteId, String technicienAssigne) {
        Incident incident = trouver(id);
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La description est obligatoire");
        }
        if (priorite == null || priorite.isBlank()) {
            throw new IllegalArgumentException("La priorité est obligatoire");
        }
        if (posteId == null) {
            throw new IllegalArgumentException("Le posteId est obligatoire");
        }
        incident.setDescription(description);
        incident.setPriorite(priorite);
        incident.setPosteId(posteId);
        incident.setTechnicienAssigne(technicienAssigne);
        return repository.save(incident);
    }

    public void supprimer(Long id) {
        trouver(id);
        repository.deleteById(id);
    }

    public Incident changerStatut(Long id, String nouveauStatut) {
        Incident incident = trouver(id);
        // Vérification du statut actuel de l'incident avant de changer le statut
        if ("FERME".equals(incident.getStatut())) {
            throw new IllegalStateException("Impossible de changer le statut d'un incident déjà fermé");
        }
        enregistrerChangement(id, incident.getStatut(), nouveauStatut);
        incident.setStatut(nouveauStatut);
        if ("RESOLU".equals(nouveauStatut) || "FERME".equals(nouveauStatut)) {
            if (incident.getDateResolution() == null) {
                incident.setDateResolution(LocalDateTime.now());
            }
        } else {
            incident.setDateResolution(null);
        }
        return repository.save(incident);
    }

    /** Assigne un technicien à un incident et met à jour son statut. */
    public Incident assignerTechnicien(Long id, String technicien) {
        Incident incident = trouver(id);
        verifierAssignable(incident, technicien);

        incident.setTechnicienAssigne(formaterNom(technicien));

        String ancienStatut = incident.getStatut();
        if ("OUVERT".equals(ancienStatut)) {
            incident.setStatut("ASSIGNE");
            enregistrerChangement(id, ancienStatut, "ASSIGNE");
        }
        return repository.save(incident);
    }

    private void verifierAssignable(Incident incident, String technicien) {
        if ("RESOLU".equals(incident.getStatut()) || "FERME".equals(incident.getStatut())) {
            throw new IllegalStateException("Impossible d'assigner un technicien à un incident déjà résolu ou fermé");
        }
        if (technicien == null || technicien.isBlank()) {
            throw new IllegalArgumentException("Le nom du technicien est obligatoire");
        }
    }

    private String formaterNom(String nom) {
        String nomNettoye = nom.trim();
        return Character.toUpperCase(nomNettoye.charAt(0)) + nomNettoye.substring(1).toLowerCase();
    }

    /** Calcule le délai cible de résolution (en heures) selon la priorité, plafonné. */
    public int calculerDelaiCibleHeures(String priorite, int heuresEcoulees) {
        if (heuresEcoulees <= 0) {
            return 0;
        }
        if (priorite.equals("HAUTE")) {
            return Math.min(heuresEcoulees * FACTEUR_HAUTE, PLAFOND_HAUTE_HEURES);
        }
        if (priorite.equals("MOYENNE")) {
            return Math.min(heuresEcoulees, PLAFOND_MOYENNE_HEURES);
        }
        return Math.min(heuresEcoulees / DIVISEUR_BASSE, PLAFOND_BASSE_HEURES);
    }

public String exporterCsv() {
    StringBuilder csv = new StringBuilder("id,description,priorite,statut,posteId,dateSignalement,technicienAssigne\n");
    for (Incident incident : repository.findAll()) {
        csv.append(incident.getId()).append(',')
           .append('"').append(incident.getDescription().replace("\"", "\"\"")).append('"').append(',')
           .append(incident.getPriorite()).append(',')
           .append(incident.getStatut()).append(',')
           .append(incident.getPosteId()).append(',')
           .append(incident.getDateSignalement()).append(',')
           .append(incident.getTechnicienAssigne() == null ? "" : incident.getTechnicienAssigne())
           .append('\n');
    }
    return csv.toString();
}

    public List<ChangementStatut> historique(Long id) {
        trouver(id);
        return historiques.getOrDefault(id, List.of());
    }
}
