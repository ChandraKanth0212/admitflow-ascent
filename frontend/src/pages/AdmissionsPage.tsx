
import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { apiGet, ApiError } from '../lib/api'

interface Admission {
  id: number
  enquiryId: number
  courseId: number
  courseName: string
  studentName: string
  studentPhone: string
  academicSession: string
  admissionNumber: string
  status: string
}

export default function AdmissionsPage() {
  const navigate = useNavigate()

  const [admissions, setAdmissions] = useState<Admission[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    let mounted = true

    async function loadAdmissions() {
      try {
        const data = await apiGet<Admission[]>('/api/v1/admissions')

        if (mounted) {
          setAdmissions(data)
          setError('')
        }
      } catch (err) {
        if (!mounted) return

        if (err instanceof ApiError && err.status === 401) {
          navigate('/login', { replace: true })
          return
        }

        setError(
          err instanceof Error
            ? err.message
            : 'Unable to load admissions.',
        )
      } finally {
        if (mounted) setLoading(false)
      }
    }

    loadAdmissions()

    return () => {
      mounted = false
    }
  }, [navigate])

  return (
    <main className="min-h-screen bg-slate-50">

      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-5 py-4">

          <Link to="/dashboard" className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-indigo-700 text-xl font-bold text-white">
              A
            </div>

            <div>
              <h1 className="text-xl font-bold text-slate-900">
                AdmitFlow
              </h1>
              <p className="text-xs text-slate-500">
                Ascent Academy
              </p>
            </div>
          </Link>

          <nav className="flex gap-3">
            <Link
              to="/enquiries"
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
            >
              Enquiries
            </Link>

            <Link
              to="/dashboard"
              className="rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800"
            >
              Dashboard
            </Link>
          </nav>

        </div>
      </header>

      <div className="mx-auto max-w-7xl px-5 py-10">

        <div className="mb-8">
          <p className="text-sm font-semibold uppercase tracking-wider text-indigo-700">
            Admissions management
          </p>

          <h2 className="mt-2 text-3xl font-bold text-slate-900">
            Admissions register
          </h2>

          <p className="mt-2 text-slate-500">
            View admissions created from student enquiries.
          </p>
        </div>

        {error && (
          <div
            role="alert"
            className="mb-6 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700"
          >
            {error}
          </div>
        )}

        <section className="mb-7 grid gap-5 sm:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <p className="text-sm font-medium text-slate-500">
              Total admissions
            </p>

            <p className="mt-3 text-4xl font-bold text-slate-900">
              {loading ? '—' : admissions.length}
            </p>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
            <p className="text-sm font-medium text-slate-500">
              Active admissions
            </p>

            <p className="mt-3 text-4xl font-bold text-indigo-700">
              {loading
                ? '—'
                : admissions.filter((item) => item.status === 'ACTIVE').length}
            </p>
          </div>
        </section>

        <section className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm">

          <div className="border-b border-slate-200 px-6 py-5">
            <h3 className="text-lg font-bold text-slate-900">
              All admissions
            </h3>

            <p className="mt-1 text-sm text-slate-500">
              Admission records belonging to your institution.
            </p>
          </div>

          {loading ? (
            <div className="p-12 text-center text-slate-500">
              Loading admissions...
            </div>
          ) : admissions.length === 0 ? (
            <div className="p-12 text-center">
              <p className="font-semibold text-slate-700">
                No admissions found
              </p>
              <p className="mt-2 text-sm text-slate-500">
                Convert a new enquiry to create an admission.
              </p>

              <Link
                to="/enquiries"
                className="mt-5 inline-block rounded-lg bg-indigo-700 px-5 py-3 text-sm font-semibold text-white hover:bg-indigo-800"
              >
                Go to enquiries
              </Link>
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full min-w-[850px] text-left text-sm">
                <thead className="bg-slate-50 text-slate-600">
                  <tr>
                    <th className="px-6 py-4 font-semibold">Admission no.</th>
                    <th className="px-6 py-4 font-semibold">Student</th>
                    <th className="px-6 py-4 font-semibold">Course</th>
                    <th className="px-6 py-4 font-semibold">Session</th>
                    <th className="px-6 py-4 font-semibold">Enquiry ID</th>
                    <th className="px-6 py-4 font-semibold">Status</th>
                  </tr>
                </thead>

                <tbody className="divide-y divide-slate-100">
                  {admissions.map((admission) => (
                    <tr key={admission.id} className="hover:bg-slate-50">
                      <td className="px-6 py-4 font-semibold text-indigo-700">
                        {admission.admissionNumber}
                      </td>

                      <td className="px-6 py-4">
                        <p className="font-semibold text-slate-800">
                          {admission.studentName}
                        </p>
                        <p className="mt-1 text-xs text-slate-500">
                          {admission.studentPhone}
                        </p>
                      </td>

                      <td className="px-6 py-4 text-slate-700">
                        {admission.courseName}
                      </td>

                      <td className="px-6 py-4 text-slate-700">
                        {admission.academicSession}
                      </td>

                      <td className="px-6 py-4 text-slate-700">
                        #{admission.enquiryId}
                      </td>

                      <td className="px-6 py-4">
                        <span className="rounded-full bg-green-100 px-3 py-1 text-xs font-semibold text-green-700">
                          {admission.status}
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

        </section>

      </div>

      <footer className="border-t border-slate-200 bg-white px-5 py-5 text-center text-xs text-slate-400">
        AdmitFlow · Ascent Academy · Staff Portal
      </footer>

    </main>
  )
}
