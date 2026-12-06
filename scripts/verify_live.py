#!/usr/bin/env python3
"""Real servers + HTTP + SQL, always on a NEW temporary database. Requires bcrypt.
Build backend/target/backend-0.0.1-SNAPSHOT.jar and npm ci first.
No OAuth credentials are read. Synthetic identity bindings are NOT Google proof.
"""
import argparse
import http.cookiejar
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
import bcrypt

parser = argparse.ArgumentParser()
parser.add_argument('--project', type=Path, default=Path(__file__).resolve().parents[1])
parser.add_argument('--java', required=True, type=Path)
parser.add_argument('--node-bin', required=True, type=Path)
parser.add_argument('--h2-jar', required=True, type=Path)
parser.add_argument('--evidence', required=True, type=Path)
parser.add_argument('--hold', action='store_true', help='Keep servers up for browser checks until stop file or Ctrl-C (max 30 min).')
args = parser.parse_args()
project = args.project.resolve()
assert args.java.is_file() and args.h2_jar.is_file()
for port in (8080, 5173):
    with socket.socket() as sock:
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try: sock.bind(('127.0.0.1', port))
        except OSError: raise SystemExit(f'Port {port} is in use. No existing service was stopped.')
with socket.socket() as sock:
    sock.bind(('127.0.0.1', 0)); db_port = sock.getsockname()[1]
work = Path(tempfile.mkdtemp(prefix='esd-viva-'))
os.chmod(work, 0o700)
password = secrets.token_urlsafe(20)
db_password = secrets.token_urlsafe(20)
db_url = f'jdbc:h2:tcp://127.0.0.1:{db_port}/./viva'
base = 'http://localhost:5173'
processes = []
# Do not inherit Spring/Java option overrides that could redirect the demo DB.
safe_env = {key: value for key, value in os.environ.items()
            if key in {'PATH', 'HOME', 'LANG', 'LC_ALL', 'TMPDIR', 'JAVA_HOME', 'SYSTEMROOT'}}
evidence = {'applicationCommit': subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=project, text=True).strip(), 'mode': 'real Java 21 backend + Node 24 Vite + isolated H2; synthetic local identities', 'googleOAuth': 'UNVERIFIED: dummy client configuration, no real consent/account login', 'scenarios': []}

def launch(command, log, env=None, cwd=project):
    handle = (work / log).open('w')
    process = subprocess.Popen([str(x) for x in command], cwd=cwd, env=env if env is not None else safe_env, stdout=handle, stderr=subprocess.STDOUT)
    processes.append(process)
    return process

def sql(statement):
    result = subprocess.run([str(args.java), '-cp', str(args.h2_jar), 'org.h2.tools.Shell', '-url', db_url, '-user', 'sa', '-password', db_password, '-sql', statement], capture_output=True, text=True, check=True)
    if 'Error:' in result.stdout or 'Exception' in result.stderr: raise RuntimeError('Demo SQL failed; inspect temporary logs.')
    return result.stdout.strip()

class Client:
    def __init__(self):
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
    def request(self, method, path, body=None, csrf=False, token=None, raw=False):
        headers = {}
        if csrf:
            status, security, _ = self.request('GET', '/api/csrf')
            assert status == 200
            headers[security['headerName']] = token or security['token']
        if body is not None:
            headers['Content-Type'] = 'application/json'
            data = body.encode() if raw else json.dumps(body).encode()
        else: data = None
        request = urllib.request.Request(base + path, data=data, headers=headers, method=method)
        try: response = self.opener.open(request, timeout=15)
        except urllib.error.HTTPError as error: response = error
        text = response.read().decode()
        try: payload = json.loads(text)
        except json.JSONDecodeError: payload = text
        return response.status, payload, {key.lower(): value for key, value in response.headers.items()}
    def login(self, email):
        _, security, _ = self.request('GET', '/api/csrf')
        request = urllib.request.Request(base + '/api/auth/login', data=urllib.parse.urlencode({'email': email, 'password': password}).encode(), headers={'Content-Type': 'application/x-www-form-urlencoded', security['headerName']: security['token']}, method='POST')
        with self.opener.open(request, timeout=15) as response: assert response.status == 200

outreach, admin, user, anonymous = Client(), Client(), Client(), Client()

def check(name, client, method, path, body, expected, why, csrf=True, token=None, raw=False):
    status, payload, headers = client.request(method, path, body, csrf=csrf and method != 'GET', token=token, raw=raw)
    item = {'name': name, 'preconditions': 'Anonymous' if client is anonymous else 'Signed-in demo Outreach' if client is outreach else 'Signed-in demo Admin without Outreach' if client is admin else 'Signed-in ordinary demo User', 'method': method, 'path': path, 'request': body, 'csrf': 'invalid' if token else 'valid' if csrf and method != 'GET' else 'absent/not needed', 'expectedStatus': expected, 'actualStatus': status, 'code': payload.get('code') if isinstance(payload, dict) else None, 'passed': status == expected, 'explanation': why}
    evidence['scenarios'].append(item)
    print(f'{name}: {status} (expected {expected})', flush=True)
    if status != expected: raise AssertionError(name)
    return payload, headers

def start_backend(seed):
    env = safe_env.copy()
    env.update({'GOOGLE_CLIENT_ID': 'synthetic-not-a-real-google-client', 'GOOGLE_CLIENT_SECRET': 'synthetic-placeholder-not-a-secret', 'ADMIN_EMAILS': 'demo.admin@example.invalid', 'OUTREACH_DEPARTMENT_ID': '9001', 'GOOGLE_REDIRECT_URI': base + '/login/oauth2/code/google', 'SPRING_DATASOURCE_URL': db_url, 'SPRING_DATASOURCE_USERNAME': 'sa', 'SPRING_DATASOURCE_PASSWORD': db_password, 'SPRING_JPA_HIBERNATE_DDL_AUTO': 'update', 'SPRING_JPA_DEFER_DATASOURCE_INITIALIZATION': 'true', 'SPRING_SQL_INIT_MODE': 'always' if seed else 'never', 'SPRING_SQL_INIT_DATA_LOCATIONS': (work / 'seed.sql').as_uri(), 'SERVER_ADDRESS': '127.0.0.1', 'SERVER_PORT': '8080'})
    process = launch([args.java, '-jar', project / 'backend/target/backend-0.0.1-SNAPSHOT.jar'], 'backend-seed.log' if seed else 'backend-restart.log', env)
    wait_url('http://localhost:8080/api/hello', process)
    return process

def wait_url(url, process):
    for _ in range(90):
        if process.poll() is not None: raise RuntimeError(f'Server exited; inspect logs in {work}')
        try:
            with urllib.request.urlopen(url, timeout=2) as response:
                if response.status == 200: return
        except (OSError, urllib.error.URLError): pass
        time.sleep(1)
    raise RuntimeError(f'Server did not become ready: {url}')

try:
    launch([args.java, '-Dh2.bindAddress=127.0.0.1', '-cp', args.h2_jar, 'org.h2.tools.Server', '-tcp', '-tcpPort', str(db_port), '-baseDir', work, '-ifNotExists'], 'h2.log')
    time.sleep(1)
    hash_value = bcrypt.hashpw(password.encode(), bcrypt.gensalt()).decode()
    seed = (project / 'backend/src/test/resources/sql/insert_viva_reference.sql').read_text() if (project / 'backend/src/test/resources/sql/insert_viva_reference.sql').exists() else (Path(__file__).resolve().parents[1] / 'backend/src/test/resources/sql/insert_viva_reference.sql').read_text()
    for identifier, email, role, employee in [(9001, 'demo.outreach@example.invalid', 'USER', 9001), (9002, 'demo.admin@example.invalid', 'ADMIN', 9002)]:
        seed += f"\nINSERT INTO accounts(id,email,password_hash,role,google_issuer,google_subject,security_version,employee_id) VALUES({identifier},'{email}','{hash_value}','{role}','https://accounts.google.com','synthetic-{identifier}',0,{employee});\n"
    (work / 'seed.sql').write_text(seed)
    backend = start_backend(True)
    env = safe_env.copy(); env['PATH'] = str(args.node_bin) + os.pathsep + env.get('PATH', '')
    frontend = launch([args.node_bin / 'node', project / 'frontend/node_modules/vite/bin/vite.js', '--host', '127.0.0.1'], 'frontend.log', env, project / 'frontend')
    wait_url(base, frontend)
    check('Vite proxy reaches backend', anonymous, 'GET', '/api/hello', None, 200, 'Real browser-origin proxy reaches running Spring Boot.')
    status, _, _ = user.request('POST', '/api/auth/register', {'email': 'demo.user@example.invalid', 'password': password}, csrf=True)
    assert status == 201
    for client, email in [(outreach, 'demo.outreach@example.invalid'), (admin, 'demo.admin@example.invalid'), (user, 'demo.user@example.invalid')]: client.login(email)
    for client, name in [(outreach, 'Outreach'), (admin, 'Admin'), (user, 'Normal User')]:
        me, _ = check(name + ' local session', client, 'GET', '/api/auth/me', None, 200, 'Session cookie authenticates the API; this is not a Google login.')
        assert me['canCreatePlacement'] == (client is outreach)
    for resource in ['organisations', 'domains', 'specialisations']:
        result, _ = check(resource + ' options', outreach, 'GET', '/api/placement-options/' + resource, None, 200, 'Existing master records, not newly created by the offer.')
        assert result
    valid = {'organisationId': 9001, 'profile': 'Live integration engineer', 'description': 'Synthetic live offer', 'domainIds': [9001,9002], 'specialisationIds': [9001,9002], 'minimumGrade': None, 'maximumIntake': 10}
    offer, headers = check('Multiple selections create', outreach, 'POST', '/api/placements', valid, 201, 'Two domains and two specialisations create four independent filter rows.')
    placement_id = offer['id']; assert headers.get('location') == f'/api/placements/{placement_id}'
    loaded, _ = check('GET saved offer', outreach, 'GET', f'/api/placements/{placement_id}', None, 200, 'Response matches persisted offer.')
    assert loaded == offer
    evidence['databaseRows'] = sql(f'SELECT id,organisation,intake,minimum_grade FROM placement WHERE id={placement_id}; SELECT placement_id,domain,specialisation FROM placement_filter WHERE placement_id={placement_id} ORDER BY id;')
    unrestricted = {**valid, 'profile': 'Live unrestricted', 'domainIds': [], 'specialisationIds': []}
    unfiltered, _ = check('No restrictions create', outreach, 'POST', '/api/placements', unrestricted, 201, 'Zero filter rows and NULL grade mean unrestricted.')
    assert unfiltered['domains'] == [] and unfiltered['specialisations'] == [] and unfiltered['minimumGrade'] is None
    evidence['unrestrictedRows'] = sql(f'SELECT COUNT(*) AS filter_count FROM placement_filter WHERE placement_id={unfiltered["id"]};')
    for name, patch, why in [
        ('Missing organisation', {'organisationId': None}, 'Required reference.'), ('Invalid organisation', {'organisationId': -1}, 'Positive ID required.'), ('Unknown organisation', {'organisationId': 999999}, 'Existing organisation required.'),
        ('Empty profile', {'profile': ''}, 'Nonblank profile required.'), ('Empty description', {'description': ' '}, 'Nonblank description required.'),
        ('Zero intake', {'maximumIntake': 0}, 'Positive maximum intake required.'), ('Negative intake', {'maximumIntake': -1}, 'Positive maximum intake required.'),
        ('Invalid grade format', {'minimumGrade': '1e2'}, 'Grade must be a plain JSON decimal, not a string/exponent.'),
        ('Unknown domain', {'domainIds': [999999]}, 'Every domain reference must exist.'), ('Unknown specialisation', {'specialisationIds': [999999]}, 'Every specialisation reference must exist.'),
        ('Duplicate domains', {'domainIds': [9001,9001]}, 'One row per unique selection.'), ('Duplicate specialisations', {'specialisationIds': [9001,9001]}, 'One row per unique selection.')]:
        check(name, outreach, 'POST', '/api/placements', {**valid, **patch}, 400, why)
    check('Unauthenticated create', anonymous, 'POST', '/api/placements', valid, 401, 'Valid CSRF does not authenticate a caller.')
    check('Ordinary User denied', user, 'POST', '/api/placements', valid, 403, 'USER is not Outreach membership.')
    check('Non-Outreach Admin denied', admin, 'POST', '/api/placements', valid, 403, 'ADMIN is not Outreach membership.')
    check('Missing CSRF', outreach, 'POST', '/api/placements', valid, 403, 'Session cookies alone do not authorize mutations.', csrf=False)
    check('Invalid CSRF', outreach, 'POST', '/api/placements', valid, 403, 'CSRF_INVALID is distinct from FORBIDDEN.', token='invalid-demo-token')
    before = sql('SELECT COUNT(*) FROM placement; SELECT COUNT(*) FROM placement_filter;')
    sql('ALTER TABLE placement_filter ADD CONSTRAINT demo_fault CHECK (specialisation IS NULL OR specialisation <> 9002) NOCHECK;')
    try: check('Database conflict and rollback', outreach, 'POST', '/api/placements', valid, 409, 'A temporary demo-only DB constraint fails after writes; the transaction rolls back the offer and filters.')
    finally: sql('ALTER TABLE placement_filter DROP CONSTRAINT demo_fault;')
    after = sql('SELECT COUNT(*) FROM placement; SELECT COUNT(*) FROM placement_filter;')
    # Shell adds timings; compare actual count rows only.
    counts = lambda output: [line.strip() for line in output.splitlines() if line.strip().isdigit()]
    assert counts(before) == counts(after)
    evidence['rollbackCounts'] = {'before': counts(before), 'after': counts(after)}
    sql('UPDATE accounts SET employee_id=NULL WHERE id=9001;')
    check('Revoked Outreach denied', outreach, 'POST', '/api/placements', valid, 403, 'Current membership is checked without logging out.')
    sql('UPDATE accounts SET employee_id=9001 WHERE id=9001;')
    courses, _ = check('Existing course catalog', user, 'GET', '/api/courses', None, 200, 'Ordinary users retain course read access.')
    target = courses[0]
    course_body = {'courseCode': target['courseCode'], 'name': 'Live updated course', 'credits': 3, 'capacity': 30, 'schedule': 'Demo Monday', 'specialization': 'Demo systems', 'prerequisiteIds': []}
    check('User cannot update course', user, 'PUT', f'/api/courses/{target["id"]}', course_body, 403, 'Course writes stay Admin-only.')
    check('Admin updates course', admin, 'PUT', f'/api/courses/{target["id"]}', course_body, 200, 'Existing course update still works.')
    check('Admin deletes course', admin, 'DELETE', f'/api/courses/{target["id"]}', None, 204, 'Only disposable synthetic course data is changed.')
    # Reopen the same temporary file-backed database across a real backend restart.
    backend.terminate(); backend.wait(timeout=20)
    backend = start_backend(False)
    outreach = Client(); outreach.login('demo.outreach@example.invalid')
    persisted, _ = check('Persistence after backend restart', outreach, 'GET', f'/api/placements/{placement_id}', None, 200, 'Saved rows survive restart; initialization inserts are not rerun.')
    assert persisted == offer
    # Check only the OAuth redirect; do not contact Google with dummy configuration.
    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, req, fp, code, msg, headers, newurl): return None
    try: urllib.request.build_opener(NoRedirect).open(base + '/oauth2/authorization/google')
    except urllib.error.HTTPError as result:
        assert result.code == 302
        destination = urllib.parse.urlparse(result.headers['Location'])
        callback = urllib.parse.parse_qs(destination.query)['redirect_uri'][0]
        assert destination.hostname == 'accounts.google.com' and callback == base + '/login/oauth2/code/google'
        evidence['oauthRedirect'] = {'status': 302, 'host': destination.hostname, 'callback': callback, 'realLoginVerified': False}
    evidence['passed'] = True
    args.evidence.parent.mkdir(parents=True, exist_ok=True)
    args.evidence.write_text(json.dumps(evidence, indent=2) + '\n')
    # Only this private /tmp file contains generated local-demo credentials; never commit it.
    (work / 'browser-login.json').write_text(json.dumps({'url': base, 'email': 'demo.outreach@example.invalid', 'password': password, 'adminEmail': 'demo.admin@example.invalid', 'userEmail': 'demo.user@example.invalid'}))
    (work / 'runtime.json').write_text(json.dumps({'dbUrl': db_url, 'dbPassword': db_password, 'java': str(args.java), 'h2Jar': str(args.h2_jar)}))
    print(f'PASS. Private runtime directory: {work}', flush=True)
    if args.hold:
        print(f'Servers held for browser checks. Create {work}/STOP to finish.', flush=True)
        deadline = time.time() + 1800
        while time.time() < deadline and not (work / 'STOP').exists(): time.sleep(1)
finally:
    for process in reversed(processes):
        if process.poll() is None:
            process.terminate()
            try: process.wait(timeout=15)
            except subprocess.TimeoutExpired: process.kill()
