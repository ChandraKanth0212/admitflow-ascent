
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { ApiError, loginStaff } from '../lib/api'

export default function LoginPage() {
  const navigate = useNavigate()

  const [institutionCode, setInstitutionCode] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setLoading(true)

    try {
      await loginStaff({
        institutionCode: institutionCode.trim(),
        email: email.trim(),
        password,
      })

      navigate('/dashboard', { replace: true })
    } catch (err) {
      if (err instanceof ApiError) {
        setError(err.message)
      } else {
        setError('Unable to connect to AdmitFlow. Check the backend server.')
      }
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="min-h-screen bg-slate-950 flex items-center justify-center p-5">
      <div className="w-full max-w-5xl overflow-hidden rounded-3xl bg-white shadow-2xl grid md:grid-cols-2">

        <section className="hidden md:flex flex-col justify-between bg-indigo-700 p-12 text-white">
          <div>
            <div className="flex items-center gap-3">
              <div className="h-11 w-11 rounded-xl bg-white text-indigo-700 flex items-center justify-center text-2xl font-bold">
                A
              </div>
              <span className="text-2xl font-bold tracking-tight">
                AdmitFlow
              </span>
            </div>

            <div className="mt-24">
              <p className="text-indigo-200 text-sm uppercase tracking-widest">
                Admissions management
              </p>

              <h1 className="mt-4 text-4xl font-bold leading-tight">
                Manage admissions.
                <br />
                Simplify journeys.
              </h1>

              <p className="mt-6 max-w-sm text-indigo-100 leading-7">
                A unified workspace for managing student enquiries,
                courses and admissions.
              </p>
            </div>
          </div>

          <p className="text-sm text-indigo-200">
            AdmitFlow · Ascent Academy
          </p>
        </section>

        <section className="flex items-center justify-center px-7 py-12 sm:px-12">
          <div className="w-full max-w-md">

            <div className="md:hidden mb-10">
              <div className="flex items-center gap-3">
                <div className="h-10 w-10 rounded-xl bg-indigo-700 text-white flex items-center justify-center font-bold text-xl">
                  A
                </div>
                <span className="text-2xl font-bold text-slate-900">
                  AdmitFlow
                </span>
              </div>
            </div>

            <div>
              <p className="text-sm font-semibold text-indigo-700">
                STAFF PORTAL
              </p>

              <h2 className="mt-3 text-3xl font-bold text-slate-900">
                Welcome back
              </h2>

              <p className="mt-2 text-slate-500">
                Sign in to access your admissions workspace.
              </p>
            </div>

            <form onSubmit={handleSubmit} className="mt-9 space-y-5">

              <div>
                <label
                  htmlFor="institutionCode"
                  className="block text-sm font-semibold text-slate-700 mb-2"
                >
                  Institution code
                </label>

                <input
                  id="institutionCode"
                  type="text"
                  required
                  autoComplete="organization"
                  placeholder="Enter institution code"
                  value={institutionCode}
                  onChange={(e) => setInstitutionCode(e.target.value)}
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none transition focus:border-indigo-600 focus:ring-4 focus:ring-indigo-100"
                />
              </div>

              <div>
                <label
                  htmlFor="email"
                  className="block text-sm font-semibold text-slate-700 mb-2"
                >
                  Email address
                </label>

                <input
                  id="email"
                  type="email"
                  required
                  autoComplete="username"
                  placeholder="name@institution.com"
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none transition focus:border-indigo-600 focus:ring-4 focus:ring-indigo-100"
                />
              </div>

              <div>
                <label
                  htmlFor="password"
                  className="block text-sm font-semibold text-slate-700 mb-2"
                >
                  Password
                </label>

                <input
                  id="password"
                  type="password"
                  required
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none transition focus:border-indigo-600 focus:ring-4 focus:ring-indigo-100"
                />
              </div>

              {error && (
                <div
                  role="alert"
                  className="rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
                >
                  {error}
                </div>
              )}

              <button
                type="submit"
                disabled={loading}
                className="w-full rounded-xl bg-indigo-700 px-4 py-3.5 font-semibold text-white shadow-lg shadow-indigo-100 transition hover:bg-indigo-800 disabled:cursor-not-allowed disabled:opacity-60"
              >
                {loading ? 'Signing in...' : 'Sign in to AdmitFlow'}
              </button>
            </form>

            <p className="mt-9 text-center text-xs text-slate-400">
              Secure staff access · Ascent Academy
            </p>

          </div>
        </section>

      </div>
    </main>
  )
}
