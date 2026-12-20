package com.stms.control.administration;

import com.stms.control.support.CurrentUser;
import com.stms.control.support.NotFoundException;
import com.stms.control.support.Permissions;
import com.stms.control.support.Views;
import com.stms.model.competition.CompetitionData;
import com.stms.model.competition.MatchStatus;
import com.stms.model.competition.Report;
import com.stms.model.competition.Tournament;
import com.stms.model.competition.TournamentStatus;
import com.stms.model.organization.OrganizationData;
import com.stms.model.user.User;
import com.stms.model.user.UserData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * ReportController (AdministrationControl component): platform statistics, report generation
 * and PDF export (PDF is the only export format).
 */
@RestController
@RequestMapping("/api")
@Transactional
public class ReportController {

    private final CompetitionData competitionData;
    private final OrganizationData organizationData;
    private final UserData userData;
    private final CurrentUser currentUser;

    public ReportController(CompetitionData competitionData, OrganizationData organizationData, UserData userData,
                            CurrentUser currentUser) {
        this.competitionData = competitionData;
        this.organizationData = organizationData;
        this.userData = userData;
        this.currentUser = currentUser;
    }

    public record Statistics(long users, long universities, long sports, long venues, long teams, long registrations,
                             Map<TournamentStatus, Long> tournamentsByStatus, Map<MatchStatus, Long> matchesByStatus,
                             long reports) {
    }

    public record ReportRequest(@NotBlank @Size(max = 150) String title, @NotEmpty List<Long> tournamentIds) {
    }

    @GetMapping("/admin/statistics")
    @Transactional(readOnly = true)
    public Statistics statistics() {
        currentUser.require(Permissions.VIEW_STATISTICS);
        return new Statistics(userData.countUsers(), organizationData.findAllUniversities().size(),
                organizationData.findAllSports().size(), organizationData.findAllVenues().size(),
                competitionData.countTeams(), competitionData.countRegistrations(),
                competitionData.countTournamentsByStatus(), competitionData.countMatchesByStatus(),
                competitionData.findAllReports().size());
    }

    @GetMapping("/reports")
    @Transactional(readOnly = true)
    public List<Views.ReportView> reports() {
        currentUser.require(Permissions.GENERATE_REPORTS);
        return competitionData.findAllReports().stream().map(Views::report).toList();
    }

    @GetMapping("/reports/{id}")
    @Transactional(readOnly = true)
    public Views.ReportView report(@PathVariable Long id) {
        currentUser.require(Permissions.GENERATE_REPORTS);
        return Views.report(find(id));
    }

    /** Generate Report: Report.collectStatistics() asks each covered Tournament for its statistics. */
    @PostMapping("/reports")
    @ResponseStatus(HttpStatus.CREATED)
    public Views.ReportView generate(@Valid @RequestBody ReportRequest req) {
        User user = currentUser.require(Permissions.GENERATE_REPORTS);
        List<Tournament> tournaments = new LinkedHashSet<>(req.tournamentIds()).stream()
                .map(id -> competitionData.findTournament(id).orElseThrow(() -> NotFoundException.of("Tournament", id)))
                .toList();
        Report report = competitionData.saveReport(new Report(req.title(), user, tournaments));
        return Views.report(report);
    }

    /** Export Report as PDF: Report.exportToPdf() returns the document (Base64), streamed here as a file. */
    @GetMapping("/reports/{id}/pdf")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        currentUser.require(Permissions.GENERATE_REPORTS);
        Report report = find(id);
        byte[] bytes = Base64.getDecoder().decode(report.exportToPdf());
        String fileName = "stms-report-" + report.getReportId() + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fileName).build().toString())
                .body(bytes);
    }

    private Report find(Long id) {
        return competitionData.findReport(id).orElseThrow(() -> NotFoundException.of("Report", id));
    }
}
