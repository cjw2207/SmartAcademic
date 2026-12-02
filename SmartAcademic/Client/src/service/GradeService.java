package service;
public class GradeService {
    public double calculate(double[] weights,double[] scores) {
        if(weights.length!=scores.length) throw new IllegalArgumentException("평가 항목 수가 일치하지 않습니다.");
        double sum=0,total=0;
        for(int i=0;i<weights.length;i++){
            if(weights[i]<0 || scores[i]<0 || scores[i]>100) throw new IllegalArgumentException("입력 범위를 확인하세요.");
            total+=weights[i]; sum+=weights[i]*scores[i]/100.0;
        }
        if(Math.abs(total-100)>0.001) throw new IllegalArgumentException("반영 비율의 합은 100%여야 합니다.");
        return sum;
    }
}
