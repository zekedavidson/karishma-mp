USE spp;
INSERT INTO grade_scale(grade,min_score,grade_points) VALUES ('O',90,10),('A+',80,9),('A',70,8),('B+',60,7),('B',55,6),('C',50,5),('P',40,4),('F',0,0);
INSERT INTO settings(id,at_risk_below,attendance_required,current_week_override) VALUES(1,50,75,8);
