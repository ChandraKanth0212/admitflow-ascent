
import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import {
  apiGet,
  ApiError,
  logoutStaff,
} from '../lib/api'

interface Course {
  id: number
  name: string
  code: string
  active: boolean
}

interface Enquiry {
  id: number
  courseName: string
  studentName: string
  status: string
}

interface EnquiryPage {
  items: Enquiry[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export default function DashboardPage() {
  const navigate = useNavigate()

  const [courses, setCourses] = useState<Course[]>([])
  const [enquiries, setEnquiries] = useState<Enquiry[]>([])
  const [totalEnquiries, setTotalEnquiries] = useState(0)

  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [loggingOut, setLoggingOut] = useState(false)

  useEffect(() => {
    let mounted = true

    async function loadDashboard() {
      try {
        const [courseData, enquiryData] = await Promise.all([
          apiGet<Course[]>('/api/v1/courses'),
          apiGet<EnquiryPage>(
            '/api/v1/enquiries?page=0&size=5',
          ),
        ])

        if (mounted) {
          setCourses(courseData)
          setEnquiries(enquiryData.items)
          setTotalEnquiries(enquiryData.totalElements)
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
            : 'Unable to load dashboard data.',
        )
      } finally {
        if (mounted) {
          setLoading(false)
        }
      }
    }

    loadDashboard()

    return () => {
      mounted = false
    }
  }, [navigate])

  async function handleLogout() {
    setLoggingOut(true)
    setError('')

    try {
      await logoutStaff()
      navigate('/login', { replace: true })
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : 'Logout failed.',
      )
      setLoggingOut(false)
    }
  }

  return (
    <main className="min-h-screen bg-slate-50">

      {/* Header */}
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-5 py-4">

          <Link
            to="/dashboard"
            className="flex items-center gap-3"
          >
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

          {/* Navigation */}
          <nav className="flex flex-wrap items-center gap-3">

            <Link
              to="/enquiries"
              className="rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white transition hover:bg-indigo-800"
            >
              Manage enquiries
            </Link>

            <Link
              to="/admissions"
              className="rounded-lg border border-indigo-200 px-4 py-2 text-sm font-semibold text-indigo-700 transition hover:bg-indigo-50"
            >
              Admissions
            </Link>

            <button
              type="button"
              onClick={handleLogout}
              disabled={loggingOut}
              className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 transition hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-50"
            >
              {loggingOut ? 'Signing out...' : 'Sign out'}
            </button>

          </nav>
        </div>
      </header>

      {/* Dashboard content */}
      <div className="mx-auto max-w-7xl px-5 py-10">

        <div className="mb-9">
          <p className="text-sm font-semibold uppercase tracking-wider text-indigo-700">
            Overview
          </p>

          <h2 className="mt-2 text-3xl font-bold text-slate-900">
            Admissions dashboard
          </h2>

          <p className="mt-2 text-slate-500">
            Welcome to your student admissions workspace.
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

        {loading ? (
          <div className="rounded-2xl border border-slate-200 bg-white p-12 text-center text-slate-500">
            Loading dashboard...
          </div>
        ) : (
          <>
            {/* Summary cards */}
            <section className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <p className="text-sm font-medium text-slate-500">
                  Available courses
                </p>

                <p className="mt-3 text-4xl font-bold text-slate-900">
                  {courses.length}
                </p>

                <p className="mt-2 text-sm text-slate-500">
                  Institution courses
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <p className="text-sm font-medium text-slate-500">
                  Total enquiries
                </p>

                <p className="mt-3 text-4xl font-bold text-slate-900">
                  {totalEnquiries}
                </p>

                <p className="mt-2 text-sm text-slate-500">
                  Enquiries recorded
                </p>
              </div>

              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
                <p className="text-sm font-medium text-slate-500">
                  Active courses
                </p>

                <p className="mt-3 text-4xl font-bold text-indigo-700">
                  {courses.filter((course) => course.active).length}
                </p>

                <p className="mt-2 text-sm text-slate-500">
                  Available for enquiries
                </p>
              </div>

            </section>

            {/* Courses and enquiries */}
            <section className="mt-9 grid gap-6 lg:grid-cols-2">

              {/* Available courses */}
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">

                <h3 className="text-lg font-bold text-slate-900">
                  Available courses
                </h3>

                <p className="mt-1 text-sm text-slate-500">
                  Courses belonging to your institution
                </p>

                <div className="mt-5 space-y-3">
                  {courses.length === 0 ? (
                    <p className="text-sm text-slate-500">
                      No active courses found.
                    </p>
                  ) : (
                    courses.map((course) => (
                      <div
                        key={course.id}
                        className="flex items-center justify-between rounded-xl bg-slate-50 p-4"
                      >
                        <div>
                          <p className="font-semibold text-slate-800">
                            {course.name}
                          </p>

                          <p className="mt-1 text-xs text-slate-500">
                            {course.code}
                          </p>
                        </div>

                        <span className="rounded-full bg-green-100 px-3 py-1 text-xs font-semibold text-green-700">
                          Active
                        </span>
                      </div>
                    ))
                  )}
                </div>

                <Link
                  to="/enquiries"
                  className="mt-5 inline-block text-sm font-semibold text-indigo-700 hover:text-indigo-900"
                >
                  Create an enquiry →
                </Link>

              </div>

              {/* Recent enquiries */}
              <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">

                <div className="flex items-center justify-between gap-3">
                  <div>
                    <h3 className="text-lg font-bold text-slate-900">
                      Recent enquiries
                    </h3>

                    <p className="mt-1 text-sm text-slate-500">
                      Latest student enquiry records
                    </p>
                  </div>

                  <Link
                    to="/enquiries"
                    className="text-sm font-semibold text-indigo-700 hover:text-indigo-900"
                  >
                    View all →
                  </Link>
                </div>

                <div className="mt-5 space-y-3">

                  {enquiries.length === 0 ? (
                    <p className="text-sm text-slate-500">
                      No enquiries found.
                    </p>
                  ) : (
                    enquiries.map((enquiry) => (
                      <div
                        key={enquiry.id}
                        className="rounded-xl bg-slate-50 p-4"
                      >
                        <div className="flex items-center justify-between gap-3">
                          <p className="font-semibold text-slate-800">
                            {enquiry.studentName}
                          </p>

                          <span
                            className={`rounded-full px-3 py-1 text-xs font-semibold ${
                              enquiry.status === 'CONVERTED'
                                ? 'bg-green-100 text-green-700'
                                : 'bg-indigo-100 text-indigo-700'
                            }`}
                          >
                            {enquiry.status}
                          </span>
                        </div>

                        <p className="mt-1 text-sm text-slate-500">
                          {enquiry.courseName} · Enquiry #{enquiry.id}
                        </p>
                      </div>
                    ))
                  )}

                </div>

                <Link
                  to="/enquiries"
                  className="mt-5 inline-block rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800"
                >
                  Manage enquiries
                </Link>

              </div>

            </section>

            {/* Admissions shortcut */}
            <section className="mt-7 rounded-2xl border border-indigo-100 bg-indigo-50 p-6 sm:flex sm:items-center sm:justify-between">
              <div>
                <h3 className="text-lg font-bold text-slate-900">
                  Admissions register
                </h3>

                <p className="mt-1 text-sm text-slate-600">
                  View students successfully converted from enquiries.
                </p>
              </div>

              <Link
                to="/admissions"
                className="mt-4 inline-block rounded-lg bg-indigo-700 px-5 py-3 text-sm font-semibold text-white hover:bg-indigo-800 sm:mt-0"
              >
                View admissions →
              </Link>
            </section>

          </>
        )}

      </div>

      <footer className="border-t border-slate-200 bg-white px-5 py-5 text-center text-xs text-slate-400">
        AdmitFlow · Ascent Academy · Staff Portal
      </footer>

    </main>
  )
}
