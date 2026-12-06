export const options = {
  organisations: [{ id: 1, name: 'Example Organisation' }],
  domains: [{ id: 2, label: 'Computer Science · 2026 · BTech' }, { id: 3, label: 'Engineering · 2027 · MTech' }],
  specialisations: [{ id: 4, code: 'AI', name: 'Artificial Intelligence' }, { id: 5, code: 'SYS', name: 'Systems' }],
}
export const saved = { id: 12, organisation: options.organisations[0], profile: 'Saved server profile', description: 'Saved server description', domains: [], specialisations: [], minimumGrade: null, maximumIntake: 10 }
export const validForm = () => ({ organisationId: '1', profile: 'Engineer', description: 'Graduate role', domainIds: [], specialisationIds: [], minimumGrade: '', maximumIntake: '10' })
export function reply(body, status = 200) { return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }) }
export function deferred() { let resolve; let reject; const promise = new Promise((yes, no) => { resolve = yes; reject = no }); return { promise, resolve, reject } }
