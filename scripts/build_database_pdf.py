#!/usr/bin/env python3
"""Rebuild the submission PDF from repository SQL. Requires reportlab."""
from pathlib import Path
from html import escape
import textwrap
from reportlab.pdfgen import canvas
from reportlab.lib.colors import HexColor, white
from reportlab.platypus import Paragraph
from reportlab.lib.styles import ParagraphStyle

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'output/pdf/academic-erp-placement-database-design.pdf'
OUT.parent.mkdir(parents=True, exist_ok=True)
W, H = 595.28, 841.89
NAVY, BLUE, INK, MUTED, PALE = map(HexColor, ['#13263E','#235BC4','#24364B','#586B80','#EDF3FA'])
c = canvas.Canvas(str(OUT), pagesize=(W,H))
c.setTitle('Academic ERP | Placement Add Offer: Database Design')
c.setAuthor('Saksham Bharadwaj')
page = 0
y = 0
style = ParagraphStyle('body', fontName='Helvetica', fontSize=10.5, leading=15, textColor=INK)

def begin(section, title, subtitle):
    global page,y
    if page: c.showPage()
    page += 1
    c.setFillColor(NAVY); c.rect(0,H-12,W,12,fill=1,stroke=0)
    c.setFont('Helvetica-Bold',9); c.setFillColor(BLUE); c.drawString(42,H-43,'ACADEMIC ERP  /  8.4 PLACEMENT ADD OFFER')
    c.setFont('Helvetica',9);c.setFillColor(MUTED);c.drawString(42,H-64,section.upper())
    c.setFont('Helvetica-Bold',24);c.setFillColor(NAVY);c.drawString(42,H-98,title)
    y=H-122
    para(subtitle)
    c.setStrokeColor(HexColor('#D9E2ED'));c.line(42,43,W-42,43)
    c.setFont('Helvetica',8);c.setFillColor(MUTED)
    c.drawString(42,29,'Saksham Bharadwaj | Database design submission | 8 December 2026')
    c.drawRightString(W-42,29,str(page))

def para(text, size=10.5, gap=12):
    global y
    st=ParagraphStyle('p',parent=style,fontSize=size,leading=size*1.42)
    p=Paragraph(text,st);_,h=p.wrap(W-84,H)
    if y-h<60: raise ValueError(f'Overflow on page {page}: {text[:45]}')
    p.drawOn(c,42,y-h); y-=h+gap

def heading(text):
    global y
    y-=5;c.setFont('Helvetica-Bold',13);c.setFillColor(NAVY);c.drawString(42,y,text);y-=22

def box(x, top, width, title, rows):
    height=30+len(rows)*15+12
    c.setFillColor(PALE);c.setStrokeColor(HexColor('#CEDBEA'));c.roundRect(x,top-height,width,height,7,fill=1,stroke=1)
    c.setFillColor(NAVY);c.setFont('Helvetica-Bold',12);c.drawString(x+12,top-21,title)
    c.setFont('Helvetica',9.2);c.setFillColor(INK)
    for i,row in enumerate(rows):c.drawString(x+12,top-42-i*15,row)
    return height

def line(x1,y1,x2,y2,label,lx,ly):
    c.setStrokeColor(BLUE);c.setLineWidth(1.3);c.line(x1,y1,x2,y2)
    c.setFillColor(INK);c.setFont('Helvetica',9);c.drawString(lx,ly,label)

def sql(path):
    global y
    para(escape(path),9)
    lines=[]
    for row in (ROOT/path).read_text().splitlines():
        lines.extend(textwrap.wrap(row,width=91,replace_whitespace=False,drop_whitespace=False,subsequent_indent='  ') or [''])
    size=8.4;leading=11.5
    if y-len(lines)*leading<65: size=7.7;leading=10.4
    if y-len(lines)*leading<65:raise ValueError(f'SQL too long: {path}')
    c.setFillColor(PALE);c.roundRect(36,y-len(lines)*leading-10,W-72,len(lines)*leading+17,5,fill=1,stroke=0)
    c.setFillColor(INK);c.setFont('Courier',size)
    for row in lines:c.drawString(43,y,row);y-=leading
    y-=24

begin('Submission overview','Database design & integrity','Conceptual design, object-relational mapping and implemented SQL for the assigned placement-offer feature.')
heading('Scope and source of truth')
para('The implemented feature creates an offer for one existing organisation, with independent domain and specialisation selections, an optional minimum grade and a required positive maximum intake. Course Update/Delete and authentication remain separate existing features.')
para('Application baseline: <b>6bae74227fd04159eea2478ae826d8c4fe94f9c7</b><br/>Repository: sakshambharadwaj/academic-erp-placement-offer. Includes read-only View Offers. This documentation refresh leaves application entity mappings and production SQL unchanged.')
heading('Confirmed ER versus implementation choices')
para('<b>Confirmed:</b> Placement, Placement_Filter, Organisations, Domains and Specialisation attributes and foreign-key arrows; Employees.department points to Departments.department_id. Specialisation.code is unique and required.')
para('<b>Chosen and documented:</b> independent selections use exactly one populated dimension per filter row; one required organisation per offer; empty dimensions are unrestricted; SQL types and nullability implement the stated requirements. The supplied ER does not specify filter-pair semantics or explicit crow\'s-foot cardinalities.')
para('<b>Approved security extension:</b> Account-to-Employee is a nullable unique association established from a verified Google identity and trusted pre-provisioned Employee. It is not an ER-invented Outreach role. No Placement-to-Account creator field or Domain-to-Specialisation relationship is added.')
heading('Reading order')
para('2 Conceptual placement model &nbsp; / &nbsp; 3 Employee identity model<br/>4 Logical ORM and integrity &nbsp; / &nbsp; 5 CREATE SQL<br/>6 ALTER SQL &nbsp; / &nbsp; 7 Test INSERT SQL<br/>8 Security integration SQL &nbsp; / &nbsp; 9 Upgrade and verification')
para('<b>Verification boundary:</b> 179 backend and 92 frontend tests, JAR build and frontend build/lint passed. The user verified Outreach Google login in Safari, capability true, HTTP 201 and offer #2 read-back. Separate Admin and Normal User Google-login demonstrations are not yet verified.',gap=0)

begin('A / Conceptual design','Placement classes','Cardinalities below describe the implemented model. Attribute names are Java concepts; ER / SQL mappings are detailed on page 4.')
box(42,660,230,'Organisation',['Long id (PK)','String name','String address'])
box(42,500,230,'Placement',['Long id (PK)','Organisation organisation (required)','String profile; String description','Integer intake (maximum intake)','BigDecimal minimumGrade (optional)'])
line(155,573,155,500,'1 organisation / 0..* placements',170,535)
box(322,500,230,'PlacementFilter',['Long id (PK)','Placement placement (required)','Domain domain (optional)','Specialisation specialisation (optional)'])
line(272,435,322,435,'',0,0)
c.setFont('Helvetica',8);c.drawString(277,450,'1 : 0..*')
box(42,288,230,'Domain',['Long id (ER domain_id)','String program; String batch','Integer capacity','String qualification'])
box(322,288,230,'Specialisation',['Long id (ER specialisation_id)','String code; String name','String description','Integer year; Integer creditsRequired'])
line(388,398,155,288,'0..* filters / 0..1 domain',70,340)
line(465,398,465,288,'',0,0)
c.setFont('Helvetica',8);c.drawString(475,342,'0..* filters');c.drawString(475,329,'0..1 spec.')
y=156
para('<b>Filter invariant:</b> exactly one of domain or specialisation is populated. A placement owns zero or more filter rows; each row belongs to exactly one placement. A referenced master may be shared by many offers.',size=10)
para('Two domains + two specialisations = four independent rows. There is no paired filter, Cartesian product or domain-specialisation FK.',size=10,gap=0)

begin('A / Security association','Employee-based authorization','Employee-to-Department is preserved from the ER. Account linkage is the approved security integration extension, separate from ADMIN/USER.')
box(42,650,240,'Account',['Long id; String email (unique, required)','String passwordHash (optional BCrypt)','AccountRole role (ADMIN / USER)','String googleIssuer; String googleSubject','long securityVersion','Employee employee (optional, unique FK)'])
box(312,650,240,'Employee',['Long id (ER employee_id)','String firstName; String lastName','String email (unique, required)','String title; String photographPath','Department department (optional)'])
line(282,570,312,570,'',0,0)
c.setFont('Helvetica',8);c.drawString(284,587,'0..1');c.drawString(284,551,'0..1')
box(312,420,240,'Department',['Long id (ER department_id)','String name','Integer capacity'])
line(432,533,432,420,'',0,0)
c.setFont('Helvetica',9);c.drawString(443,480,'0..* employees');c.drawString(443,465,'0..1 department')
y=301
para('One account may link to at most one employee, and an employee to at most one account. A department can contain many employees. Missing membership is valid stored data but never grants placement access.')
para('<b>Initial linking:</b> Google verified email matches a trusted Employee record; the Account stores the employee FK and stable issuer/subject. Public registration can neither create Employee records nor choose a department. Email collisions fail for trusted reconciliation.')
para('<b>Each protected request:</b> check authenticated account/version, Google binding, current employee association and current department ID against OUTREACH_DEPARTMENT_ID. Removing the link or changing department revokes capability on the next request. ADMIN alone does not bypass this check.')
para('Source: entity/Account.java, Employee.java, Department.java; security/OutreachAuthorization.java; service/AccountService.java (under backend/src/main/java/com/example/backend).',size=9,gap=0)

begin('B / Logical design','ORM and eligibility semantics','JPA entities use identity-generated Long / BIGINT keys. Foreign keys point to authoritative master records; an offer never creates a new master implicitly.')
for title,text in [
('Organisation, Domain, Specialisation','Organisation maps to organisations(id); Domain to domains(domain_id); Specialisation to specialisation(specialisation_id). Master strings are VARCHAR(255), addresses/descriptions TEXT. Specialisation.code is NOT NULL UNIQUE. ER year maps to academic_year (INTEGER); counts are INTEGER; batch is a string.'),
('Placement','placement(id): organisation BIGINT NOT NULL is a lazy mandatory ManyToOne; profile/description are TEXT NOT NULL; intake INTEGER NOT NULL CHECK &gt; 0; minimum_grade DECIMAL(19,6) nullable. filters is OneToMany(mappedBy="placement"), cascade ALL, orphanRemoval=true.'),
('PlacementFilter','placement_filter(id): lazy mandatory ManyToOne placement_id and nullable ManyToOne domain/specialisation. XOR CHECK permits exactly one dimension. UNIQUE(placement_id,domain) and UNIQUE(placement_id,specialisation) prohibit duplicates. H2 allows multiple NULLs in those unique constraints; this is tested.'),
('Ownership and indexes','Cascade is limited to owned filter rows. Master references have no cascade; database FKs reject deletion of referenced masters. Indexes cover placement.organisation and filter placement_id/domain/specialisation. Entity collection getters are read-only.'),
('Unrestricted is a deliberate meaning','No rows for a dimension = no restriction in that dimension; NULL grade = no minimum. OR within a dimension, AND between independent dimensions. A future evaluator must test NOT EXISTS(filter for dimension) OR matching filter. An inner join alone would wrongly exclude unrestricted offers.'),
('Numeric and validation boundaries','BigDecimal / DECIMAL(19,6) allows 13 integer and 6 fractional digits; no grade-scale range is assumed. Intake is positive, up to Java INTEGER storage maximum 2,147,483,647. API text limits (profile 150, description 5000) are request-contract limits; SQL keeps TEXT. Bean Validation rejects blank text and excess grade precision. No organisation/profile business uniqueness is invented.')]:
 heading(title);para(text,size=10,gap=8)

begin('C / Implementation','CREATE: placement tables','Actual repository SQL, wrapped for readability. Execute once only on a confirmed compatible Phase 2 database lacking these five tables; follow with the ALTER script.')
sql('backend/sql/phase3/create_placement.sql')
para('This script changes no existing Account, Employee, Department or Course table. Strict CREATE rejects existing tables so an unknown schema cannot be silently treated as compatible.',size=10)

begin('C / Implementation','ALTER: constraints & indexes','Actual additive SQL. Existing invalid rows cause failure rather than deletion or normalization. IF NOT EXISTS checks names; operators must also inspect definitions.')
sql('backend/sql/phase3/alter_placement.sql')
heading('How integrity is enforced')
para('ck_placement_intake rejects zero and negative intake. ck_filter_one_dimension rejects both-null and both-populated filter rows. The two unique constraints reject repeated selections within an offer while allowing the same master in different offers.')
para('Foreign keys from CREATE prevent orphaned filters and invalid master references. Required columns prevent missing organisation, parent, intake or text. SQL does not impose an invented grade range, relationship between domains and specialisations, or uniqueness of job profiles.')
heading('Consistency evidence')
para('PlacementSqlUpgradeTests applies CREATE and ALTER, validates JPA mappings, exercises integrity violations, reruns ALTER and verifies repeated CREATE fails. PlacementPersistenceTests covers the nine zero/one/many combinations with null and present grade, exact D+S counts, master reuse and nullable uniqueness.')
para('Source: backend/src/test/java/com/example/backend/persistence/PlacementSqlUpgradeTests.java and PlacementPersistenceTests.java.',size=9)

begin('C / Implementation','INSERT: isolated sample data','Actual fixture SQL. Run only in an empty disposable database after CREATE + ALTER. It is under test resources, never automatically loaded into the deployed application.')
sql('backend/src/test/resources/sql/insert_placement_fixture.sql')
heading('What the fixture demonstrates')
para('The first offer has no filter rows and NULL grade: unrestricted. The second has one domain and two specialisations: three filter rows. All organisation and eligibility references resolve to the same authoritative fixture masters.')
para('The separate live-runner fixture, backend/src/test/resources/sql/insert_viva_reference.sql, adds synthetic employee/department and reference records in a newly allocated temporary database. The runner generates local credentials at runtime; no passwords, OAuth secrets or database files are committed.')

begin('C / Security integration','Existing Phase 2 extension','Actual manual H2 SQL. This is included to explain the authentication association; do not rerun it on an already upgraded database. It assumes the baseline accounts table exists.')
sql('backend/sql/phase2-h2.sql')
para('The relationship employees.department -> departments.department_id is preserved. accounts.employee_id is an approved security extension. Google issuer/subject form a unique pair; security_version invalidates stale sessions. No new separate Outreach role is stored.',size=10)

begin('Deployment / Evidence','Upgrade without data loss','The default development ddl-auto=update is preserved. A reviewed SQL upgrade and ddl-auto=validate are the deployment approach; Hibernate validation alone does not audit every CHECK or index.')
for title,text in [
('1. Inspect and back up','Stop the application and back up H2 files. Record current schema, counts and account/employee associations. Do not open or modify the live database as part of these tests. A Phase 2 database must not receive the Phase 2 extension again without an explicit need.'),
('2. Choose the correct upgrade','If all five placement tables are absent, apply CREATE then ALTER. If tables already exist, compare every column, FK, check and index; preserve existing masters and IDs. Skip CREATE for a correct existing schema. Any mismatch needs an explicit additive reconciliation, not a drop/recreate or fixture overwrite.'),
('3. Fail visibly and verify','H2 DDL can auto-commit. On failure, inspect or restore the backup; do not assume a DDL transaction rolled back. Store script hashes/results in the operator log. Start with ddl-auto=validate and check old account, employee, department, course and prerequisite data are intact.'),
('4. Keep demo data separate','Production master records come from the authoritative administrative process. There is no production INSERT requirement. The Phase 6 runner creates its own private temporary H2 database and does not accept an external database URL. Fixtures and transient fault checks never touch real project data.'),
('5. Evidence and remaining manual work','8 December audit: 179 backend and 92 frontend tests, JAR build and frontend build/lint pass. Historical fresh-clone, synthetic live/browser and restart checks apply to c308a8b. The user verified Outreach Google login, capability true, HTTP 201 and offer #2 read-back in Safari. Separate Admin and Normal User Google-login demonstrations are not yet verified. See docs/evidence/final-manual-oauth.json for attribution and limits.')]:
 heading(title);para(text,size=10,gap=9)
heading('Submission companions')
para('docs/phase6-readiness.md: setup and evidence boundaries<br/>docs/phase6-exception-matrix.md: exact executed requests and SQL counts<br/>docs/viva-guide.md: 17 oral answers and real Google checklist<br/>docs/phase-3-persistence.md: original design decisions and migration detail',size=9,gap=0)
c.save()
print(OUT)
