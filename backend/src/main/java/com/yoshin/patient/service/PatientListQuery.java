package com.yoshin.patient.service;

import com.yoshin.common.error.BadRequestException;
import com.yoshin.patient.api.PatientDtos.PatientSummary;
import com.yoshin.patient.domain.RiskLevel;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * FR-10 patient list: one query joining the user's name, the latest check-in and open alert counts, so the
 * list stays fast for hundreds of patients (NFR-5). Default order: risk (HIGH first), then the longest time
 * since the last check-in (never checked in first).
 */
@Component
class PatientListQuery {

    /** Allowed {@code sort} keys → JPQL expressions. */
    private static final Map<String, String> SORTS = Map.of(
            "risk", "case p.riskLevel when com.yoshin.patient.domain.RiskLevel.HIGH then 0 "
                    + "when com.yoshin.patient.domain.RiskLevel.WATCH then 1 else 2 end",
            "lastCheckInAt", "(select max(c.checkedInAt) from CheckIn c where c.patientId = p.id and c.deletedAt is null)",
            "name", "lower(u.displayName)",
            "surgeryDate", "p.surgeryDate",
            "dischargeDate", "p.dischargeDate");

    private static final String SELECT = """
            select p.id, u.displayName, u.phone, p.riskLevel, p.surgeryType, p.surgeryDate, p.dischargeDate,
                   (select max(c.checkedInAt) from CheckIn c where c.patientId = p.id and c.deletedAt is null),
                   (select count(a) from Alert a where a.patientId = p.id and a.deletedAt is null
                      and a.status = com.yoshin.alert.domain.AlertStatus.OPEN)
            """;

    private static final String FROM_WHERE = """
            from Patient p join AppUser u on u.id = p.userId
            where p.assignedClinicianId = :clinicianId and p.deletedAt is null
              and (:risk is null or p.riskLevel = :risk)
              and (:q is null or lower(u.displayName) like :q or u.phone like :q or lower(cast(p.id as string)) like :q)
            """;

    private final EntityManager em;

    PatientListQuery(EntityManager em) {
        this.em = em;
    }

    Page<PatientSummary> find(UUID clinicianId, RiskLevel risk, String q, Pageable pageable) {
        String pattern = q == null || q.isBlank() ? null
                : "%" + q.trim().toLowerCase(Locale.ROOT).replace("\\", "").replace("%", "").replace("_", "") + "%";

        TypedQuery<Object[]> query = em.createQuery(SELECT + FROM_WHERE + " order by " + orderBy(pageable.getSort()),
                Object[].class);
        TypedQuery<Long> count = em.createQuery("select count(p) " + FROM_WHERE, Long.class);
        for (TypedQuery<?> tq : List.of(query, count)) {
            tq.setParameter("clinicianId", clinicianId);
            tq.setParameter("risk", risk);
            tq.setParameter("q", pattern);
        }
        if (pageable.isPaged()) {
            query.setFirstResult((int) pageable.getOffset());
            query.setMaxResults(pageable.getPageSize());
        }
        List<PatientSummary> rows = query.getResultList().stream()
                .map(r -> new PatientSummary((UUID) r[0], (String) r[1], (String) r[2], (RiskLevel) r[3], (String) r[4],
                        (LocalDate) r[5], (LocalDate) r[6], (Instant) r[7], (Long) r[8]))
                .toList();
        return new PageImpl<>(rows, pageable, count.getSingleResult());
    }

    /** Whitelisted sort keys only (never concatenates client text into JPQL); the id keeps paging stable. */
    private static String orderBy(Sort sort) {
        if (sort.isUnsorted()) {
            return SORTS.get("risk") + " asc, " + SORTS.get("lastCheckInAt") + " asc nulls first, p.id";
        }
        StringBuilder sb = new StringBuilder();
        for (Sort.Order o : sort) {
            String expr = SORTS.get(o.getProperty());
            if (expr == null) {
                throw new BadRequestException("Cannot sort by '" + o.getProperty() + "'; use one of " + SORTS.keySet());
            }
            boolean desc = o.isDescending();
            // "risk,desc" means most severe first, which is ascending on the severity rank
            if (o.getProperty().equals("risk")) {
                desc = !desc;
            }
            sb.append(expr).append(desc ? " desc" : " asc").append(desc ? " nulls last" : " nulls first").append(", ");
        }
        return sb.append("p.id").toString();
    }
}
