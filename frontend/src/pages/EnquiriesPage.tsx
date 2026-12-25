
import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { apiGet, apiPost, ApiError } from '../lib/api'

interface Course {
  id: number
  name: string
  code: string
  active: boolean
}

interface Enquiry {
  id: number
  courseId: number
  courseName: string
  studentName: string
  studentPhone: string
  parentPhone: string
  studentEmail?: string
  source?: string
  status: string
  notes?: string
}

interface EnquiryPage {
  items: Enquiry[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

interface AdmissionResponse {
  id: number
  admissionNumber: string
  status: string
}

export default function EnquiriesPage() {
  const navigate = useNavigate()

  const [courses, setCourses] = useState<Course[]>([])
  const [enquiries, setEnquiries] = useState<Enquiry[]>([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')

  const [form, setForm] = useState({
    courseId: '',
    studentName: '',
    studentPhone: '',
    parentPhone: '',
    studentEmail: '',
    source: 'WEBSITE',
    notes: '',
  })

  const [selectedEnquiry, setSelectedEnquiry] =
    useState<Enquiry | null>(null)

  const [admissionForm, setAdmissionForm] = useState({
    academicSession: '2026-27',
    admissionNumber: '',
  })

  async function loadData() {
    const [courseData, enquiryData] = await Promise.all([
      apiGet<Course[]>('/api/v1/courses'),
      apiGet<EnquiryPage>(
        '/api/v1/enquiries?page=0&size=100',
      ),
    ])

    setCourses(courseData)
    setEnquiries(enquiryData.items)
  }

  useEffect(() => {
    let active = true

    async function load() {
      try {
        const [courseData, enquiryData] = await Promise.all([
          apiGet<Course[]>('/api/v1/courses'),
          apiGet<EnquiryPage>(
            '/api/v1/enquiries?page=0&size=100',
          ),
        ])

        if (active) {
          setCourses(courseData)
          setEnquiries(enquiryData.items)
        }
      } catch (err) {
        if (!active) return

        if (err instanceof ApiError && err.status === 401) {
          navigate('/login', { replace: true })
        } else {
          setError(
            err instanceof Error
              ? err.message
              : 'Unable to load enquiries.',
          )
        }
      } finally {
        if (active) setLoading(false)
      }
    }

    load()

    return () => {
      active = false
    }
  }, [navigate])

  function updateField(
    field: keyof typeof form,
    value: string,
  ) {
    setForm((previous) => ({
      ...previous,
      [field]: value,
    }))
  }

  async function createEnquiry(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setSuccess('')

    try {
      await apiPost<Enquiry>('/api/v1/enquiries', {
        ...form,
        courseId: Number(form.courseId),
      })

      setForm({
        courseId: '',
        studentName: '',
        studentPhone: '',
        parentPhone: '',
        studentEmail: '',
        source: 'WEBSITE',
        notes: '',
      })

      await loadData()
      setSuccess('New enquiry created successfully.')
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : 'Unable to create enquiry.',
      )
    } finally {
      setSaving(false)
    }
  }

  async function convertToAdmission(
    event: FormEvent<HTMLFormElement>,
  ) {
    event.preventDefault()

    if (!selectedEnquiry) return

    setSaving(true)
    setError('')
    setSuccess('')

    try {
      const admission = await apiPost<AdmissionResponse>(
        `/api/v1/enquiries/${selectedEnquiry.id}/admission`,
        admissionForm,
      )

      await loadData()

      setSuccess(
        `Admission ${admission.admissionNumber} created successfully.`,
      )

      setSelectedEnquiry(null)

      setAdmissionForm({
        academicSession: '2026-27',
        admissionNumber: '',
      })
    } catch (err) {
      setError(
        err instanceof ApiError
          ? err.message
          : 'Unable to convert enquiry.',
      )
    } finally {
      setSaving(false)
    }
  }

  return (
    <main className="min-h-screen bg-slate-50">

      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-7xl items-center justify-between px-5 py-4">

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

          <Link
            to="/dashboard"
            className="rounded-lg border border-slate-200 px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-100"
          >
            Dashboard
          </Link>

        </div>
      </header>

      <div className="mx-auto max-w-7xl px-5 py-9">

        <div className="mb-8">
          <p className="text-sm font-semibold uppercase tracking-wider text-indigo-700">
            Admissions management
          </p>

          <h2 className="mt-2 text-3xl font-bold text-slate-900">
            Enquiries
          </h2>

          <p className="mt-2 text-slate-500">
            Create, track and convert student enquiries.
          </p>
        </div>

        {error && (
          <div role="alert" className="mb-5 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
            {error}
          </div>
        )}

        {success && (
          <div role="status" className="mb-5 rounded-xl border border-green-200 bg-green-50 p-4 text-sm text-green-700">
            {success}
          </div>
        )}

        <section className="grid gap-7 lg:grid-cols-[1fr_1.3fr]">

          <div className="h-fit rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">

            <h3 className="text-xl font-bold text-slate-900">
              Create enquiry
            </h3>

            <p className="mt-1 text-sm text-slate-500">
              Enter student and parent details.
            </p>

            <form onSubmit={createEnquiry} className="mt-6 space-y-4">

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Select course *
                </label>

                <select
                  required
                  value={form.courseId}
                  onChange={(e) => updateField('courseId', e.target.value)}
                  className="w-full rounded-xl border border-slate-200 bg-white px-4 py-3 outline-none focus:border-indigo-600"
                >
                  <option value="">Choose course</option>
                  {courses.map((course) => (
                    <option key={course.id} value={course.id}>
                      {course.name} ({course.code})
                    </option>
                  ))}
                </select>
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Student name *
                </label>
                <input
                  required
                  value={form.studentName}
                  onChange={(e) => updateField('studentName', e.target.value)}
                  placeholder="Enter student name"
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                />
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Student mobile *
                </label>
                <input
                  required
                  type="tel"
                  value={form.studentPhone}
                  onChange={(e) => updateField('studentPhone', e.target.value)}
                  placeholder="Student phone number"
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                />
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Parent mobile *
                </label>
                <input
                  required
                  type="tel"
                  value={form.parentPhone}
                  onChange={(e) => updateField('parentPhone', e.target.value)}
                  placeholder="Parent phone number"
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                />
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Student email
                </label>
                <input
                  type="email"
                  value={form.studentEmail}
                  onChange={(e) => updateField('studentEmail', e.target.value)}
                  placeholder="student@example.com"
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                />
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Enquiry source
                </label>
                <select
                  value={form.source}
                  onChange={(e) => updateField('source', e.target.value)}
                  className="w-full rounded-xl border border-slate-200 bg-white px-4 py-3 outline-none focus:border-indigo-600"
                >
                  <option value="WEBSITE">Website</option>
                  <option value="WALK_IN">Walk-in</option>
                  <option value="PHONE">Phone</option>
                  <option value="REFERRAL">Referral</option>
                  <option value="SOCIAL_MEDIA">Social media</option>
                </select>
              </div>

              <div>
                <label className="mb-2 block text-sm font-semibold text-slate-700">
                  Notes
                </label>
                <textarea
                  rows={3}
                  value={form.notes}
                  onChange={(e) => updateField('notes', e.target.value)}
                  placeholder="Optional enquiry notes"
                  className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                />
              </div>

              <button
                type="submit"
                disabled={saving || courses.length === 0}
                className="w-full rounded-xl bg-indigo-700 px-5 py-3 font-semibold text-white hover:bg-indigo-800 disabled:opacity-50"
              >
                {saving ? 'Saving...' : 'Create enquiry'}
              </button>

            </form>
          </div>

          <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">

            <div className="flex items-center justify-between gap-3">
              <div>
                <h3 className="text-xl font-bold text-slate-900">
                  All enquiries
                </h3>
                <p className="mt-1 text-sm text-slate-500">
                  Institution enquiry records
                </p>
              </div>

              <span className="rounded-full bg-indigo-100 px-3 py-1 text-sm font-semibold text-indigo-700">
                {enquiries.length} records
              </span>
            </div>

            {loading ? (
              <p className="mt-8 text-center text-slate-500">
                Loading enquiries...
              </p>
            ) : enquiries.length === 0 ? (
              <p className="mt-8 text-center text-slate-500">
                No enquiries recorded yet.
              </p>
            ) : (
              <div className="mt-6 space-y-4">

                {enquiries.map((enquiry) => (
                  <article
                    key={enquiry.id}
                    className="rounded-xl border border-slate-200 p-4"
                  >
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div>
                        <h4 className="font-bold text-slate-900">
                          {enquiry.studentName}
                        </h4>
                        <p className="mt-1 text-sm text-slate-500">
                          {enquiry.courseName}
                        </p>
                        <p className="mt-1 text-xs text-slate-400">
                          Enquiry #{enquiry.id}
                        </p>
                      </div>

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

                    <div className="mt-4 grid gap-2 text-sm text-slate-600 sm:grid-cols-2">
                      <p>Student: {enquiry.studentPhone}</p>
                      <p>Parent: {enquiry.parentPhone}</p>
                      {enquiry.studentEmail && (
                        <p className="sm:col-span-2">
                          Email: {enquiry.studentEmail}
                        </p>
                      )}
                    </div>

                    {enquiry.status === 'NEW' && (
                      <button
                        type="button"
                        onClick={() => {
                          setSelectedEnquiry(enquiry)
                          setError('')
                          setSuccess('')
                        }}
                        className="mt-4 rounded-lg bg-indigo-700 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-800"
                      >
                        Convert to admission
                      </button>
                    )}

                  </article>
                ))}

              </div>
            )}
          </div>

        </section>

        {selectedEnquiry && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/50 p-4">
            <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl">

              <h3 className="text-xl font-bold text-slate-900">
                Convert enquiry
              </h3>

              <p className="mt-2 text-sm text-slate-500">
                Convert {selectedEnquiry.studentName} into an admission.
              </p>

              <form onSubmit={convertToAdmission} className="mt-5 space-y-4">

                <div>
                  <label className="mb-2 block text-sm font-semibold text-slate-700">
                    Academic session *
                  </label>
                  <input
                    required
                    value={admissionForm.academicSession}
                    onChange={(e) => setAdmissionForm((prev) => ({
                      ...prev,
                      academicSession: e.target.value,
                    }))}
                    className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                  />
                </div>

                <div>
                  <label className="mb-2 block text-sm font-semibold text-slate-700">
                    Admission number *
                  </label>
                  <input
                    required
                    value={admissionForm.admissionNumber}
                    onChange={(e) => setAdmissionForm((prev) => ({
                      ...prev,
                      admissionNumber: e.target.value,
                    }))}
                    placeholder="ADM-2026-001"
                    className="w-full rounded-xl border border-slate-200 px-4 py-3 outline-none focus:border-indigo-600"
                  />
                </div>

                <div className="flex gap-3">
                  <button
                    type="button"
                    disabled={saving}
                    onClick={() => setSelectedEnquiry(null)}
                    className="flex-1 rounded-xl border border-slate-200 px-4 py-3 font-semibold text-slate-700"
                  >
                    Cancel
                  </button>

                  <button
                    type="submit"
                    disabled={saving}
                    className="flex-1 rounded-xl bg-indigo-700 px-4 py-3 font-semibold text-white hover:bg-indigo-800 disabled:opacity-50"
                  >
                    {saving ? 'Converting...' : 'Confirm admission'}
                  </button>
                </div>

              </form>
            </div>
          </div>
        )}

      </div>

    </main>
  )
}
