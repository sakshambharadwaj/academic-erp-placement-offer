-- VIVA ONLY. Used by scripts/verify_live.py in a newly allocated temporary DB.
-- Never execute against an existing project database. No upsert or delete statements.
INSERT INTO departments(department_id,name,capacity) VALUES(9001,'Demo Outreach',10),(9002,'Demo Administration',10);
INSERT INTO employees(employee_id,first_name,last_name,email,department)
 VALUES(9001,'Demo','Outreach','demo.outreach@example.invalid',9001),
       (9002,'Demo','Admin','demo.admin@example.invalid',9002);
INSERT INTO organisations(id,name,address) VALUES(9001,'Demo Research Labs','Synthetic address');
INSERT INTO domains(domain_id,program,batch,capacity,qualification)
 VALUES(9001,'MTech CSE','2026',40,'MTech'),(9002,'iMTech ECE','2026',40,'iMTech');
INSERT INTO specialisation(specialisation_id,code,name,description,academic_year,credits_required)
 VALUES(9001,'DEMO-TS','Theory & Systems','Synthetic reference',2026,20),
       (9002,'DEMO-DS','Data Science','Synthetic reference',2026,20);
