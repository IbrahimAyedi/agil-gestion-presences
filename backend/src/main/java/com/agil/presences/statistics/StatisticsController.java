package com.agil.presences.statistics;

import com.agil.presences.common.security.Actor;
import com.agil.presences.statistics.StatisticsDtos.StatisticsView;
import com.agil.presences.statistics.StatisticsDtos.StudentHistoryView;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/students/{id}/history")
    public StudentHistoryView studentHistory(
            Actor actor,
            @PathVariable("id") UUID studentId,
            @RequestParam(required = false) UUID classId) {
        return statisticsService.getStudentHistory(actor, studentId, classId);
    }

    @GetMapping("/statistics")
    public StatisticsView statistics(
            Actor actor,
            @RequestParam(required = false) UUID classId) {
        return statisticsService.getStatistics(actor, classId);
    }
}
