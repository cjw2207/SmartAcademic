package service;

import model.*;
import java.time.*;
import java.util.*;
import java.util.stream.*;

/** Deterministic, explainable planning recommendations; no network or AI service required. */
public final class ProductivityService {
    public static final class Recommendation {
        public final Assignment assignment;
        public final long daysLeft;
        public final int score;
        public final String reason;
        Recommendation(Assignment a,long d,int s,String r){assignment=a;daysLeft=d;score=s;reason=r;}
    }
    public List<Recommendation> priorities(AppData data,LocalDate today){
        List<Recommendation> result=new ArrayList<>();
        for(Assignment a:data.assignments){
            if(!a.getTasks().isEmpty()&&a.getRemainingTaskCount()==0)continue;
            long days=java.time.temporal.ChronoUnit.DAYS.between(today,a.getDueDate());
            int urgency=days<0?100:days==0?90:days<=2?75:days<=7?50:20;
            int score=Math.min(100,urgency+Math.min(20,(100-a.getProgressPercent())/5));
            String reason=days<0?"기한 초과":days==0?"오늘 마감":days<=2?"48시간 이내":days<=7?"이번 주 마감":"미리 준비";
            result.add(new Recommendation(a,days,score,reason));
        }
        result.sort(Comparator.comparingInt((Recommendation r)->r.score).reversed().thenComparing(r->r.assignment.getDueDate()));
        return result;
    }
    public double completionRate(AppData data){
        if(data.assignments.isEmpty())return 0;
        return 100.0*data.assignments.stream().filter(a->!a.getTasks().isEmpty()&&a.getRemainingTaskCount()==0).count()/data.assignments.size();
    }
    public Map<LocalDate,Integer> workload(AppData data,LocalDate start,int days){
        Map<LocalDate,Integer> result=new LinkedHashMap<>();
        for(int i=0;i<days;i++)result.put(start.plusDays(i),0);
        for(Assignment a:data.assignments)if(result.containsKey(a.getDueDate()))result.merge(a.getDueDate(),1,Integer::sum);
        for(Exam e:data.exams)if(result.containsKey(e.getExamDate()))result.merge(e.getExamDate(),1,Integer::sum);
        return result;
    }
}
