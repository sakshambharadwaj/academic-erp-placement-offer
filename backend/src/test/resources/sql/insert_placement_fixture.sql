-- TEST/DEMO ONLY: empty disposable database after Phase 3 create+alter scripts.
-- Never run against production. No MERGE/upsert and no authoritative records overwritten.
INSERT INTO organisations(name,address) VALUES ('Fixture Organisation','Synthetic address');
INSERT INTO domains(program,batch,capacity,qualification) VALUES ('Fixture Program A','2026-A',40,'Fixture Qualification');
INSERT INTO domains(program,batch,capacity,qualification) VALUES ('Fixture Program B','2026-B',40,'Fixture Qualification');
INSERT INTO specialisation(code,name,description,academic_year,credits_required) VALUES ('FIX-A','Fixture A','Synthetic',2026,20);
INSERT INTO specialisation(code,name,description,academic_year,credits_required) VALUES ('FIX-B','Fixture B','Synthetic',2026,20);
-- Null grade and no filters: unrestricted in both dimensions.
INSERT INTO placement(organisation,profile,description,intake,minimum_grade)
 SELECT id,'Fixture unrestricted','Synthetic offer',10,NULL FROM organisations WHERE name='Fixture Organisation';
-- Independent one-domain + two-specialisation selections: exactly three rows.
INSERT INTO placement(organisation,profile,description,intake,minimum_grade)
 SELECT id,'Fixture restricted','Synthetic offer',5,7.125000 FROM organisations WHERE name='Fixture Organisation';
INSERT INTO placement_filter(placement_id,domain)
 SELECT p.id,d.domain_id FROM placement p JOIN domains d ON d.program='Fixture Program A' WHERE p.profile='Fixture restricted';
INSERT INTO placement_filter(placement_id,specialisation)
 SELECT p.id,s.specialisation_id FROM placement p JOIN specialisation s ON s.code IN ('FIX-A','FIX-B') WHERE p.profile='Fixture restricted';
