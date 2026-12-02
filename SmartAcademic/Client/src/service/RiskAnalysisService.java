package service;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import model.Assignment;
public class RiskAnalysisService {
    public String analyze(Assignment a, LocalDate today) {
        long days=ChronoUnit.DAYS.between(today,a.getDueDate());
        if(a.getRemainingTaskCount()==0 && !a.getTasks().isEmpty()) return "완료";
        if(days<0) return "마감 지남";
        if(days<=1 && a.getProgressPercent()<80) return "위험";
        if(days<=3 && a.getProgressPercent()<60) return "주의";
        if(days<=7 && a.getProgressPercent()<40) return "주의";
        return "양호";
    }
}
