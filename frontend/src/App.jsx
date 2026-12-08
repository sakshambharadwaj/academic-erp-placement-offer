import { useEffect, useMemo, useState } from 'react'
import { getErrorMessage, getCsrfToken } from './api/client'
import PlacementOfferForm from './components/PlacementOfferForm'
import PlacementOffers from './components/PlacementOffers'
import './App.css'

const initialForm = {
  courseCode: '',
  name: '',
  credits: '',
  capacity: '',
  schedule: '',
  specialization: '',
  prerequisiteIds: [],
}

async function requestDashboard() {
  const accountResponse = await fetch('/api/auth/me', { credentials: 'include' })
  if (accountResponse.status === 401) return { status: 'signedOut' }
  if (!accountResponse.ok) {
    throw new Error(await getErrorMessage(accountResponse))
  }
  const account = await accountResponse.json()

  const coursesResponse = await fetch('/api/courses', { credentials: 'include' })
  if (coursesResponse.status === 401) return { status: 'signedOut' }
  if (coursesResponse.status === 403) return { status: 'forbidden', account }
  if (!coursesResponse.ok) {
    throw new Error(await getErrorMessage(coursesResponse))
  }
  return { status: 'ready', account, courses: await coursesResponse.json() }
}

function LocalPasswordSetup({ onSaved }) {
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function submitPassword(event) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const csrf = await getCsrfToken()
      const response = await fetch('/api/auth/password', {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          [csrf.headerName]: csrf.token,
        },
        body: JSON.stringify({ password }),
      })
      if (!response.ok) throw new Error(await getErrorMessage(response))
      setPassword('')
      await onSaved()
    } catch (requestError) {
      setError(requestError.message || 'Unable to set a local password.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="password-setup" onSubmit={submitPassword}>
      <label className="form-field">
        <span>Create a password for email sign-in</span>
        <input
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          minLength="8"
          maxLength="72"
          autoComplete="new-password"
          required
        />
      </label>
      {error && <p className="form-error" role="alert">{error}</p>}
      <button className="button button-primary" disabled={busy} type="submit">
        {busy ? 'Saving…' : 'Set password'}
      </button>
    </form>
  )
}

function App() {
  const [pageState, setPageState] = useState('loading')
  const [authUser, setAuthUser] = useState(null)
  const [courses, setCourses] = useState([])
  const [pageError, setPageError] = useState('')
  const [notice, setNotice] = useState('')
  const [authMode, setAuthMode] = useState('login')
  const [authEmail, setAuthEmail] = useState('')
  const [authPassword, setAuthPassword] = useState('')
  const [authBusy, setAuthBusy] = useState(false)
  const [authError, setAuthError] = useState('')
  const [authNotice, setAuthNotice] = useState('')
  const [search, setSearch] = useState('')
  const [specializationFilter, setSpecializationFilter] = useState('')
  const [editingCourse, setEditingCourse] = useState(null)
  const [form, setForm] = useState(initialForm)
  const [formError, setFormError] = useState('')
  const [saving, setSaving] = useState(false)
  const [deletingId, setDeletingId] = useState(null)
  const [view, setView] = useState('courses')
  const [placementBusy, setPlacementBusy] = useState(false)
  // A failed-auth draft stays in memory only and is restored only to the same account.
  const [placementDraft, setPlacementDraft] = useState(null)

  function placementAccessFailure(error, draft) {
    setPlacementDraft({ email: authUser?.email, form: draft })
    setView('courses')
    if (error.status === 401) {
      setAuthUser(null)
      setPageState('signedOut')
      setAuthNotice('Your session expired. Sign in with the same account to restore your placement draft.')
    } else {
      setAuthUser((current) => current ? { ...current, canCreatePlacement: false } : null)
      setPageError('Outreach access is no longer available. Contact your administrator. Your placement draft is kept for this session.')
    }
  }

  async function loadCourses() {
    try {
      const result = await requestDashboard()
      setAuthUser(result.account || null)
      if (result.account?.canCreatePlacement !== true) setView('courses')
      if (result.status === 'ready') setCourses(result.courses)
      setPageError('')
      setPageState(result.status)
    } catch (error) {
      setPageError(error.message || 'Unable to load courses.')
      setPageState('error')
    }
  }

  useEffect(() => {
    let active = true
    requestDashboard()
      .then((result) => {
        if (!active) return
        setAuthUser(result.account || null)
        if (result.status === 'ready') setCourses(result.courses)
        setPageState(result.status)
      })
      .catch((error) => {
        if (!active) return
        setPageError(error.message || 'Unable to load courses.')
        setPageState('error')
      })
    return () => {
      active = false
    }
  }, [])

  async function submitAuth(event) {
    event.preventDefault()
    setAuthBusy(true)
    setAuthError('')
    setAuthNotice('')
    try {
      const csrf = await getCsrfToken()
      if (authMode === 'register') {
        const response = await fetch('/api/auth/register', {
          method: 'POST',
          credentials: 'include',
          headers: {
            'Content-Type': 'application/json',
            [csrf.headerName]: csrf.token,
          },
          body: JSON.stringify({ email: authEmail.trim(), password: authPassword }),
        })
        if (!response.ok) throw new Error(await getErrorMessage(response))
        setAuthMode('login')
        setAuthPassword('')
        setAuthNotice('Account created. Sign in with your email and password.')
        return
      }

      const formData = new URLSearchParams()
      formData.set('email', authEmail.trim())
      formData.set('password', authPassword)
      const response = await fetch('/api/auth/login', {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          [csrf.headerName]: csrf.token,
        },
        body: formData,
      })
      if (!response.ok) throw new Error(await getErrorMessage(response))
      setAuthPassword('')
      await loadCourses()
    } catch (error) {
      setAuthError(error.message || 'Unable to authenticate.')
    } finally {
      setAuthBusy(false)
    }
  }

  const specializations = useMemo(
    () => [...new Set(courses.map((course) => course.specialization))].sort(),
    [courses],
  )

  const filteredCourses = useMemo(() => {
    const query = search.trim().toLowerCase()
    return courses.filter((course) => {
      const matchesSearch =
        !query ||
        [course.courseCode, course.name, course.specialization]
          .some((value) => value.toLowerCase().includes(query))
      const matchesSpecialization =
        !specializationFilter || course.specialization === specializationFilter
      return matchesSearch && matchesSpecialization
    })
  }, [courses, search, specializationFilter])
  const isAdmin = authUser?.role === 'ADMIN'

  function openEditor(course) {
    setEditingCourse(course)
    setForm({
      courseCode: course.courseCode,
      name: course.name,
      credits: String(course.credits),
      capacity: String(course.capacity),
      schedule: course.schedule,
      specialization: course.specialization,
      prerequisiteIds: course.prerequisites.map((prerequisite) =>
        String(prerequisite.id),
      ),
    })
    setFormError('')
  }

  function closeEditor() {
    if (saving) return
    setEditingCourse(null)
    setForm(initialForm)
    setFormError('')
  }

  function updateField(event) {
    const { name, value } = event.target
    setForm((current) => ({ ...current, [name]: value }))
  }

  async function saveCourse(event) {
    event.preventDefault()
    if (!editingCourse) return

    setSaving(true)
    setFormError('')
    setNotice('')
    try {
      const csrf = await getCsrfToken()
      const response = await fetch(`/api/courses/${editingCourse.id}`, {
        method: 'PUT',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          [csrf.headerName]: csrf.token,
        },
        body: JSON.stringify({
          courseCode: form.courseCode.trim(),
          name: form.name.trim(),
          credits: Number(form.credits),
          capacity: Number(form.capacity),
          schedule: form.schedule.trim(),
          specialization: form.specialization.trim(),
          prerequisiteIds: form.prerequisiteIds.map(Number),
        }),
      })
      if (!response.ok) {
        if (response.status === 401) {
          setPageState('signedOut')
          setEditingCourse(null)
          return
        }
        if (response.status === 403) {
          setPageState('forbidden')
          setEditingCourse(null)
          return
        }
        throw new Error(await getErrorMessage(response))
      }
      setEditingCourse(null)
      setNotice(`${form.courseCode.trim()} was updated.`)
      await loadCourses()
    } catch (error) {
      setFormError(error.message || 'Unable to update this course.')
    } finally {
      setSaving(false)
    }
  }

  async function deleteCourse(course) {
    const confirmed = window.confirm(
      `Delete ${course.courseCode} — ${course.name}? Its dependent courses will remain, but this prerequisite link will be removed.`,
    )
    if (!confirmed) return

    setDeletingId(course.id)
    setNotice('')
    setPageError('')
    try {
      const csrf = await getCsrfToken()
      const response = await fetch(`/api/courses/${course.id}`, {
        method: 'DELETE',
        credentials: 'include',
        headers: { [csrf.headerName]: csrf.token },
      })
      if (!response.ok) {
        if (response.status === 401) {
          setPageState('signedOut')
          return
        }
        if (response.status === 403) {
          setPageState('forbidden')
          return
        }
        throw new Error(await getErrorMessage(response))
      }
      setNotice(`${course.courseCode} was deleted.`)
      await loadCourses()
    } catch (error) {
      setPageError(error.message || 'Unable to delete this course.')
    } finally {
      setDeletingId(null)
    }
  }

  async function signOut() {
    if (placementBusy) return
    try {
      const csrf = await getCsrfToken()
      const response = await fetch('/logout', {
        method: 'POST',
        credentials: 'include',
        headers: { [csrf.headerName]: csrf.token },
      })
      if (!response.ok) {
        throw new Error(await getErrorMessage(response))
      }
      setNotice('')
      setPlacementDraft(null)
      setView('courses')
      await loadCourses()
    } catch (error) {
      setPageError(error.message || 'Unable to sign out.')
    }
  }

  if (pageState === 'loading') {
    return (
      <main className="screen-state">
        <div className="loader" aria-hidden="true" />
        <p>Loading courses…</p>
      </main>
    )
  }

  if (pageState === 'signedOut' || pageState === 'forbidden' || pageState === 'error') {
    const signedOut = pageState === 'signedOut'
    const forbidden = pageState === 'forbidden'
    return (
      <main className="screen-state">
        <div className="state-card">
          <div className="brand-mark" aria-hidden="true">A</div>
          <p className="eyebrow">Academic ERP · Course administration</p>
          <h1>
            {signedOut
              ? authMode === 'register' ? 'Create your account' : 'Sign in to Academic ERP'
              : forbidden
                ? 'Admin access required'
                : 'Could not load courses'}
          </h1>
          <p className="state-description">
            {signedOut
              ? 'Sign in with email and password or use your Google account.'
              : forbidden
                ? `Signed in as ${authUser?.email || 'a Normal User'}. Course management is available to Admin accounts only.`
                : pageError}
          </p>
          {signedOut && (
            <>
              {authNotice && <p className="auth-notice" role="status">{authNotice}</p>}
              <form className="auth-form" onSubmit={submitAuth}>
                <label className="form-field">
                  <span>Email</span>
                  <input
                    type="email"
                    value={authEmail}
                    onChange={(event) => setAuthEmail(event.target.value)}
                    autoComplete="email"
                    maxLength="254"
                    required
                  />
                </label>
                <label className="form-field">
                  <span>Password</span>
                  <input
                    type="password"
                    value={authPassword}
                    onChange={(event) => setAuthPassword(event.target.value)}
                    autoComplete={authMode === 'register' ? 'new-password' : 'current-password'}
                    minLength={authMode === 'register' ? '8' : undefined}
                    maxLength="72"
                    required
                  />
                  {authMode === 'register' && <small>Use at least 8 characters.</small>}
                </label>
                {authMode === 'register' && (
                  <p className="auth-help">
                    New accounts are Normal Users. Admin access requires a verified Google
                    account on the configured admin allowlist.
                  </p>
                )}
                {authError && <p className="form-error" role="alert">{authError}</p>}
                <button className="button button-primary auth-submit" disabled={authBusy} type="submit">
                  {authBusy
                    ? 'Please wait…'
                    : authMode === 'register' ? 'Create account' : 'Sign in'}
                </button>
              </form>
              <button
                className="button button-quiet auth-mode-toggle"
                onClick={() => {
                  setAuthMode(authMode === 'register' ? 'login' : 'register')
                  setAuthError('')
                  setAuthNotice('')
                }}
                type="button"
              >
                {authMode === 'register'
                  ? 'Already have an account? Sign in'
                  : 'New here? Create an account'}
              </button>
            </>
          )}
          {forbidden && authUser && !authUser.hasLocalPassword && (
            <LocalPasswordSetup onSaved={loadCourses} />
          )}
          {signedOut || forbidden ? (
            <div className="state-actions">
              <a className="button button-secondary" href="/oauth2/authorization/google">
                Continue with Google
              </a>
              {forbidden && (
                <button className="button button-quiet" onClick={signOut} disabled={placementBusy} type="button">
                  Sign out
                </button>
              )}
            </div>
          ) : (
            <button className="button button-primary" onClick={loadCourses} type="button">
              Try again
            </button>
          )}
        </div>
      </main>
    )
  }

  return (
    <div className="app-shell">
      <header className="topbar">
        <a className="brand" href="/" aria-label="Academic ERP home">
          <span className="brand-mark">A</span>
          <span className="brand-copy">
            <strong>Academic ERP</strong>
            <span>{view !== 'courses' ? 'Outreach placements' : isAdmin ? 'Administration' : 'Course catalog'}</span>
          </span>
        </a>
        <div className="topbar-actions">
          <span className="account-email">{authUser?.email}</span>
          <span className="role-pill"><span /> {authUser?.role === 'ADMIN' ? 'Admin' : 'Normal User'}</span>
          <button className="button button-quiet" onClick={signOut} disabled={placementBusy} type="button">
            Sign out
          </button>
        </div>
      </header>

      <nav className="feature-nav" aria-label="Academic ERP sections">
        <button type="button" className="button button-quiet" aria-current={view === 'courses' ? 'page' : undefined} disabled={placementBusy || saving || !!deletingId} onClick={() => setView('courses')}>Courses</button>
        {authUser?.canCreatePlacement === true && <button type="button" className="button button-quiet" aria-current={view === 'placement' ? 'page' : undefined} disabled={placementBusy || saving || !!deletingId} onClick={() => setView('placement')}>Create placement offer</button>}
        {authUser?.canCreatePlacement === true && <button type="button" className="button button-quiet" aria-current={view === 'offers' ? 'page' : undefined} disabled={placementBusy || saving || !!deletingId} onClick={() => setView('offers')}>View Offers</button>}
      </nav>
      {view === 'offers' && authUser?.canCreatePlacement === true && <PlacementOffers />}
      {view === 'placement' && authUser?.canCreatePlacement === true && (
        <PlacementOfferForm
          initialValues={placementDraft?.email === authUser.email ? placementDraft.form : undefined}
          onAccessFailure={placementAccessFailure}
          onBusyChange={setPlacementBusy}
          onSaved={() => { setPlacementDraft(null) }}
        />
      )}
      {view === 'courses' && <main className="dashboard">
        <section className="page-heading">
          <div>
            <p className="eyebrow">Academic operations <span>/</span> Catalog</p>
            <h1>{isAdmin ? 'Courses' : 'Course catalog'}</h1>
            <p className="page-subtitle">
              {isAdmin
                ? 'Review course details and keep prerequisite relationships up to date.'
                : 'Browse course details and prerequisites. Your account has read-only access.'}
            </p>
          </div>
          <div className="course-count">
            <span className="count-icon" aria-hidden="true">▦</span>
            <span><strong>{courses.length}</strong><small>courses in catalog</small></span>
          </div>
        </section>

        {authUser && !authUser.hasLocalPassword && (
          <section className="password-setup-card">
            <div>
              <h2>Enable email and password sign-in</h2>
              <p>Set a local password to use either sign-in method with this Google account.</p>
            </div>
            <LocalPasswordSetup onSaved={loadCourses} />
          </section>
        )}

        {pageError && (
          <div className="alert alert-error" role="alert">
            <span>{pageError}</span>
            <button onClick={() => setPageError('')} aria-label="Dismiss error" type="button">×</button>
          </div>
        )}
        {notice && (
          <div className="alert alert-success" role="status">
            <span>{notice}</span>
            <button onClick={() => setNotice('')} aria-label="Dismiss message" type="button">×</button>
          </div>
        )}

        <section className="catalog-card" aria-label="Course catalog">
          <div className="catalog-toolbar">
            <label className="search-field">
              <span className="search-icon" aria-hidden="true">⌕</span>
              <input
                aria-label="Search courses"
                placeholder="Search by course or specialization"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />
            </label>
            <label className="filter-field">
              <span className="sr-only">Filter by specialization</span>
              <select
                value={specializationFilter}
                onChange={(event) => setSpecializationFilter(event.target.value)}
              >
                <option value="">All specializations</option>
                {specializations.map((specialization) => (
                  <option key={specialization} value={specialization}>{specialization}</option>
                ))}
              </select>
            </label>
            <button className="button button-secondary refresh-button" onClick={loadCourses} type="button">
              <span aria-hidden="true">↻</span> Refresh
            </button>
          </div>

          <div className="table-scroll">
            <table>
              <thead>
                <tr>
                  <th scope="col">Course</th>
                  <th scope="col">Specialization</th>
                  <th scope="col">Credits</th>
                  <th scope="col">Capacity</th>
                  <th scope="col">Schedule</th>
                  <th scope="col">Prerequisites</th>
                  {isAdmin && <th scope="col"><span className="sr-only">Actions</span></th>}
                </tr>
              </thead>
              <tbody>
                {filteredCourses.map((course) => (
                  <tr key={course.id}>
                    <td>
                      <div className="course-cell">
                        <span className="course-avatar">{course.courseCode.slice(0, 2)}</span>
                        <span>
                          <strong>{course.courseCode}</strong>
                          <small>{course.name}</small>
                        </span>
                      </div>
                    </td>
                    <td><span className="specialization-tag">{course.specialization}</span></td>
                    <td>{course.credits}</td>
                    <td>{course.capacity}</td>
                    <td className="schedule-cell">{course.schedule}</td>
                    <td>
                      {course.prerequisites.length ? (
                        <div className="prerequisite-list">
                          {course.prerequisites.map((prerequisite) => (
                            <span className="prerequisite-chip" key={prerequisite.id}>
                              {prerequisite.courseCode}
                            </span>
                          ))}
                        </div>
                      ) : <span className="muted">None</span>}
                    </td>
                    {isAdmin && (
                      <td>
                        <div className="row-actions">
                          <button
                            className="icon-button"
                            onClick={() => openEditor(course)}
                            aria-label={`Edit ${course.courseCode}`}
                            title="Edit course"
                            type="button"
                          >✎</button>
                          <button
                            className="icon-button icon-button-danger"
                            onClick={() => deleteCourse(course)}
                            aria-label={`Delete ${course.courseCode}`}
                            title="Delete course"
                            disabled={deletingId === course.id}
                            type="button"
                          >⌫</button>
                        </div>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
            {filteredCourses.length === 0 && (
              <div className="empty-state">
                <span className="empty-icon" aria-hidden="true">▦</span>
                <h2>{courses.length ? 'No matching courses' : 'Your course catalog is empty'}</h2>
                <p>
                  {courses.length
                    ? 'Try another search term or specialization filter.'
                    : 'Course creation is handled by use case 2.2. Once courses exist, you can update or delete them here.'}
                </p>
                {(search || specializationFilter) && (
                  <button
                    className="button button-secondary"
                    onClick={() => {
                      setSearch('')
                      setSpecializationFilter('')
                    }}
                    type="button"
                  >
                    Clear filters
                  </button>
                )}
              </div>
            )}
          </div>
          <footer className="table-footer">
            Showing <strong>{filteredCourses.length}</strong> of <strong>{courses.length}</strong> courses
          </footer>
        </section>
      </main>}

      {view === 'courses' && editingCourse && (
        <div className="dialog-backdrop">
          <section
            className="editor-dialog"
            role="dialog"
            aria-modal="true"
            aria-labelledby="editor-title"
          >
            <header className="dialog-header">
              <div>
                <p className="eyebrow">Course catalog</p>
                <h2 id="editor-title">Edit course</h2>
              </div>
              <button
                className="icon-button"
                onClick={closeEditor}
                aria-label="Close editor"
                disabled={saving}
                type="button"
              >×</button>
            </header>
            <form onSubmit={saveCourse}>
              <div className="form-grid">
                <label className="form-field">
                  <span>Course code <i>*</i></span>
                  <input
                    name="courseCode"
                    value={form.courseCode}
                    onChange={updateField}
                    maxLength="30"
                    required
                  />
                </label>
                <label className="form-field">
                  <span>Course name <i>*</i></span>
                  <input
                    name="name"
                    value={form.name}
                    onChange={updateField}
                    maxLength="150"
                    required
                  />
                </label>
                <label className="form-field">
                  <span>Credits <i>*</i></span>
                  <input
                    name="credits"
                    type="number"
                    min="1"
                    value={form.credits}
                    onChange={updateField}
                    required
                  />
                </label>
                <label className="form-field">
                  <span>Capacity <i>*</i></span>
                  <input
                    name="capacity"
                    type="number"
                    min="1"
                    value={form.capacity}
                    onChange={updateField}
                    required
                  />
                </label>
                <label className="form-field">
                  <span>Schedule <i>*</i></span>
                  <input
                    name="schedule"
                    value={form.schedule}
                    onChange={updateField}
                    maxLength="200"
                    placeholder="e.g. Mon/Wed 10:00–11:30"
                    required
                  />
                </label>
                <label className="form-field">
                  <span>Specialization <i>*</i></span>
                  <input
                    name="specialization"
                    value={form.specialization}
                    onChange={updateField}
                    maxLength="100"
                    required
                  />
                </label>
                <label className="form-field form-field-wide">
                  <span>Prerequisite courses</span>
                  <select
                    multiple
                    value={form.prerequisiteIds}
                    onChange={(event) => setForm((current) => ({
                      ...current,
                      prerequisiteIds: Array.from(
                        event.target.selectedOptions,
                        (option) => option.value,
                      ),
                    }))}
                  >
                    {courses
                      .filter((course) => course.id !== editingCourse.id)
                      .map((course) => (
                        <option key={course.id} value={String(course.id)}>
                          {course.courseCode} — {course.name}
                        </option>
                      ))}
                  </select>
                  <small>Use Ctrl (Windows) or Command (Mac) to select multiple courses.</small>
                </label>
              </div>
              {formError && <p className="form-error" role="alert">{formError}</p>}
              <footer className="dialog-actions">
                <button className="button button-quiet" onClick={closeEditor} disabled={saving} type="button">
                  Cancel
                </button>
                <button className="button button-primary" disabled={saving} type="submit">
                  {saving ? 'Saving…' : 'Save changes'}
                </button>
              </footer>
            </form>
          </section>
        </div>
      )}
    </div>
  )
}

export default App
