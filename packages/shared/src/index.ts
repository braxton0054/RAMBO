export const APP_NAME = 'RAMOBO';
export const APP_TAGLINE = 'Smarter Schools. Better Management.';
export const APP_VERSION = '0.1.0';
export const MAIN_DOMAIN = 'https://mtandaolabs.com';

export type SchoolStatus =
  | 'PENDING'
  | 'TRIAL'
  | 'ACTIVE'
  | 'RESTRICTED'
  | 'SUSPENDED'
  | 'ARCHIVED'
  | 'REJECTED';

export interface School {
  id: string;
  slug: string;
  name: string;
  status: SchoolStatus;
}

export interface Plan {
  code: string;
  name: string;
  description: string;
  monthlyPriceKes: number;
  quarterlyPriceKes: number;
  annualPriceKes: number;
}

export interface PlanAdmin extends Plan {
  active: boolean;
  sortOrder: number;
}

export interface ReleaseInfo {
  platform: 'WINDOWS' | 'ANDROID' | 'WEB' | string;
  channel: string;
  version: string;
  fileName: string;
  url: string;
  sha256: string | null;
  sizeBytes: number | null;
  releaseNotes: string | null;
  available: boolean;
  publishedAt: string;
}

export interface AppVersionInfo {
  version: string;
  minimumSupported: string;
  channel: string;
  downloads: ReleaseInfo[];
}

export interface PublicSchool {
  slug: string;
  name: string;
  status: SchoolStatus;
  county: string | null;
  brandingColor: string | null;
  logoUrl: string | null;
  publicAbout: string | null;
  createdAt: string;
}

export interface Membership {
  schoolId: string;
  schoolName: string;
  schoolSlug: string;
  schoolStatus: SchoolStatus;
  roleCode: string;
}

export interface User {
  userId: string;
  email: string;
  displayName: string;
  platformRole: 'OWNER' | 'SUPER_ADMIN' | 'PLATFORM_SUPPORT' | null;
  memberships: Membership[];
}

export interface LoginResponse {
  token: string;
  expiresAt: string;
  user: User;
}

export interface RegistrationResult {
  id: string;
  slug: string;
  name: string;
  status: SchoolStatus;
  message: string;
}

export interface PlatformSummary {
  schoolsByStatus: Record<string, number>;
  totalSchools: number;
  pendingApprovals: number;
  activeTrials: number;
  activeSchools: number;
  suspendedSchools: number;
}

export interface SchoolAdminView {
  id: string;
  slug: string;
  name: string;
  status: SchoolStatus;
  email: string | null;
  phone: string | null;
  county: string | null;
  contactPerson: string | null;
  registrationNumber: string | null;
  brandingColor: string | null;
  logoUrl: string | null;
  publicAbout: string | null;
  trialStartedAt: string | null;
  trialEndsAt: string | null;
  approvedAt: string | null;
  createdAt: string;
  planCode: string | null;
  subscriptionStatus: string | null;
  currentPeriodEnd: string | null;
}

export interface SchoolMe {
  id: string;
  slug: string;
  name: string;
  status: SchoolStatus;
  email: string | null;
  phone: string | null;
  county: string | null;
  contactPerson: string | null;
  brandingColor: string | null;
  logoUrl: string | null;
  publicAbout: string | null;
  trialEndsAt: string | null;
  planCode: string | null;
  subscriptionStatus: string | null;
  currentPeriodEnd: string | null;
}

export interface SchoolDashboard {
  schoolId: string;
  schoolName: string;
  schoolSlug: string;
  schoolStatus: SchoolStatus;
  roleCode: string;
  activeLearners: number;
  activeTeamMembers: number;
}

export interface Learner {
  id: string;
  admissionNumber: string;
  firstName: string;
  lastName: string;
  status: string;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface Term {
  id: string;
  academicYearId: string;
  name: string;
  sequence: number;
  startsOn: string;
  endsOn: string;
  status: string;
}

export interface AcademicYear {
  id: string;
  name: string;
  startsOn: string;
  endsOn: string;
  status: string;
  terms: Term[];
}

export interface Stream {
  id: string;
  classId: string;
  name: string;
  classTeacherMembershipId: string | null;
  classTeacherName: string | null;
}

export interface SchoolClass {
  id: string;
  name: string;
  level: string | null;
  sortOrder: number;
  streams: Stream[];
}

export interface LearningArea {
  id: string;
  code: string;
  name: string;
}

export interface LinkedLearner {
  guardianId: string;
  learnerId: string;
  admissionNumber: string | null;
  learnerName: string;
  relationship: string;
  isPrimary: boolean;
  canPickup: boolean;
}

export interface Guardian {
  id: string;
  firstName: string;
  lastName: string;
  phone: string | null;
  email: string | null;
  relationship: string;
  learners: LinkedLearner[];
}

export type AssessmentStatus = 'DRAFT' | 'SUBMITTED' | 'APPROVED' | 'PUBLISHED';
export type CbcLevel = 'EE' | 'ME' | 'AE' | 'BE';

export interface Assessment {
  id: string;
  name: string;
  assessmentType: string;
  maxScore: number;
  status: AssessmentStatus;
  termId: string;
  termName: string;
  classId: string;
  className: string;
  streamId: string | null;
  streamName: string | null;
  learningAreaId: string;
  learningAreaName: string;
  resultCount: number;
}

export interface AssessmentResult {
  id: string;
  learnerId: string;
  admissionNumber: string;
  learnerName: string;
  score: number | null;
  level: CbcLevel | null;
  comment: string | null;
}

export interface AssessmentDetail {
  assessment: Assessment;
  results: AssessmentResult[];
}

export interface ResultInput {
  learnerId: string;
  score: number | null;
  level: CbcLevel | null;
  comment: string | null;
}

export interface StaffMember {
  membershipId: string;
  userId: string;
  email: string;
  displayName: string;
  roleCode: string;
  status: string;
  createdAt: string;
}

export interface InviteStaffResult {
  staff: StaffMember;
  temporaryPassword: string | null;
}

export interface FeeItem {
  id: string;
  name: string;
  amount: number;
  active: boolean;
}

export interface FeeCharge {
  id: string;
  description: string;
  amount: number;
  paid: number;
  outstanding: number;
  createdAt: string;
}

export interface Allocation {
  chargeId: string;
  chargeDescription: string;
  amount: number;
}

export interface Receipt {
  paymentId: string;
  receiptNumber: string | null;
  learnerId: string;
  amount: number;
  method: string;
  reference: string | null;
  allocated: number;
  unallocated: number;
  allocations: Allocation[];
  paidAt: string;
}

export interface Payment {
  id: string;
  amount: number;
  method: string;
  reference: string | null;
  receiptNumber: string | null;
  paidAt: string;
  allocations: Allocation[];
}

export interface FeeStatement {
  learnerId: string;
  learnerName: string;
  admissionNumber: string;
  totalCharged: number;
  totalPaid: number;
  balance: number;
  charges: FeeCharge[];
  payments: Payment[];
}

export type AttendanceStatus = 'PRESENT' | 'ABSENT' | 'LATE' | 'EXCUSED';

export interface AttendanceEntry {
  id: string;
  learnerId: string;
  admissionNumber: string;
  learnerName: string;
  status: AttendanceStatus;
  note: string | null;
  updatedAt: string;
}

export interface AttendanceDay {
  date: string;
  recorded: number;
  present: number;
  absent: number;
  excused: number;
  entries: AttendanceEntry[];
}

export interface ReportAssessmentLine {
  learningAreaId: string;
  learningAreaName: string;
  assessmentName: string;
  score: number | null;
  maxScore: number | null;
  level: CbcLevel | null;
}

export interface ReportArea {
  learningAreaId: string;
  learningAreaName: string;
  averagePercent: number;
  level: CbcLevel | null;
  assessments: ReportAssessmentLine[];
}

export interface ReportAttendance {
  daysRecorded: number;
  present: number;
  absent: number;
  excused: number;
}

export interface ReportCard {
  learnerId: string;
  learnerName: string;
  admissionNumber: string;
  schoolName: string;
  schoolLogoUrl: string | null;
  brandingColor: string | null;
  termName: string;
  academicYearName: string;
  termStartsOn: string;
  termEndsOn: string;
  learningAreaCount: number;
  areas: ReportArea[];
  overallPercent: number;
  overallLevel: CbcLevel | null;
  attendance: ReportAttendance;
  feesBalance: number;
  generatedAt: string;
}

export interface RegisterSchoolInput {
  schoolName: string;
  slug: string;
  contactPerson: string;
  email: string;
  phone: string;
  county: string;
  registrationNumber?: string;
  password: string;
  planCode: string;
  publicAbout?: string;
}

export class ApiError extends Error {
  status: number;
  code: string;
  fields?: Record<string, string>;

  constructor(status: number, code: string, message: string, fields?: Record<string, string>) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fields = fields;
  }
}

export interface ApiClientOptions {
  baseUrl?: string;
  fetchImpl?: typeof fetch;
  getToken?: () => string | null;
}

interface RequestOptions {
  method?: string;
  body?: unknown;
  schoolId?: string | null;
  auth?: boolean;
}

export function createApiClient({ baseUrl = '', fetchImpl = fetch, getToken }: ApiClientOptions = {}) {
  async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
    const headers: Record<string, string> = { Accept: 'application/json' };
    if (options.body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }
    const token = options.auth === false ? null : getToken?.() ?? null;
    if (token) {
      headers.Authorization = `Bearer ${token}`;
    }
    if (options.schoolId) {
      headers['X-School-Id'] = options.schoolId;
    }
    let response: Response;
    try {
      response = await fetchImpl(`${baseUrl}${path}`, {
        method: options.method ?? 'GET',
        headers,
        body: options.body === undefined ? undefined : JSON.stringify(options.body),
      });
    } catch {
      throw new ApiError(0, 'NETWORK_ERROR', 'Cannot reach the RAMOBO server. Check your connection and try again.');
    }
    if (response.status === 204) {
      return undefined as T;
    }
    const text = await response.text();
    let payload: unknown = null;
    if (text) {
      try {
        payload = JSON.parse(text);
      } catch {
        payload = null;
      }
    }
    if (!response.ok) {
      const errorPayload = (payload ?? {}) as { error?: string; message?: string; fields?: Record<string, string> };
      throw new ApiError(
        response.status,
        errorPayload.error ?? `HTTP_${response.status}`,
        errorPayload.message ?? `Request failed (${response.status})`,
        errorPayload.fields,
      );
    }
    return payload as T;
  }

  return {
    // Public
    getPlans: () => request<Plan[]>('/api/public/plans', { auth: false }),
    getPublicSchool: (slug: string) => request<PublicSchool>(`/api/public/schools/${encodeURIComponent(slug)}`, { auth: false }),
    registerSchool: (input: RegisterSchoolInput) =>
      request<RegistrationResult>('/api/public/school-registrations', {
        method: 'POST',
        body: input,
        auth: false,
      }),
    getVersion: () => request<AppVersionInfo>('/api/app/version', { auth: false }),
    getReleases: () => request<ReleaseInfo[]>('/api/public/releases', { auth: false }),

    // Auth
    login: (email: string, password: string) =>
      request<LoginResponse>('/api/auth/login', { method: 'POST', body: { email, password }, auth: false }),
    me: () => request<User>('/api/auth/me'),
    logout: () => request<void>('/api/auth/logout', { method: 'POST' }),

    // Platform
    getPlatformSummary: () => request<PlatformSummary>('/api/platform/summary'),
    getPlatformSchools: (status?: string) =>
      request<SchoolAdminView[]>(status ? `/api/platform/schools?status=${encodeURIComponent(status)}` : '/api/platform/schools'),
    approveSchool: (schoolId: string, planCode: string) =>
      request<SchoolAdminView>(`/api/platform/schools/${schoolId}/approve`, { method: 'POST', body: { planCode } }),
    rejectSchool: (schoolId: string) =>
      request<SchoolAdminView>(`/api/platform/schools/${schoolId}/reject`, { method: 'POST' }),
    suspendSchool: (schoolId: string) =>
      request<SchoolAdminView>(`/api/platform/schools/${schoolId}/suspend`, { method: 'POST' }),
    reactivateSchool: (schoolId: string) =>
      request<SchoolAdminView>(`/api/platform/schools/${schoolId}/reactivate`, { method: 'POST' }),
    getPlatformPlans: () => request<PlanAdmin[]>('/api/platform/plans'),
    createPlan: (input: {
      code: string;
      name: string;
      description: string;
      monthlyPriceKes: number;
      quarterlyPriceKes: number;
      annualPriceKes: number;
      active: boolean;
      sortOrder: number;
    }) => request<PlanAdmin>('/api/platform/plans', { method: 'POST', body: input }),
    updatePlan: (
      code: string,
      input: {
        name: string;
        description: string;
        monthlyPriceKes: number;
        quarterlyPriceKes: number;
        annualPriceKes: number;
        active: boolean;
        sortOrder: number;
      },
    ) => request<PlanAdmin>(`/api/platform/plans/${encodeURIComponent(code)}`, { method: 'PUT', body: input }),

    // School tenant workspace
    getSchoolMe: (schoolId?: string | null) => request<SchoolMe>('/api/school', { schoolId }),
    getSchoolDashboard: (schoolId?: string | null) =>
      request<SchoolDashboard>('/api/school/dashboard', { schoolId }),
    getLearners: (schoolId?: string | null) => request<Learner[]>('/api/school/learners', { schoolId }),
    createLearner: (input: { admissionNumber: string; firstName: string; lastName: string }, schoolId?: string | null) =>
      request<Learner>('/api/school/learners', { method: 'POST', body: input, schoolId }),

    // Academic structure
    getAcademicYears: (schoolId?: string | null) => request<AcademicYear[]>('/api/school/academic-years', { schoolId }),
    createAcademicYear: (input: { name: string; startsOn: string; endsOn: string }, schoolId?: string | null) =>
      request<AcademicYear>('/api/school/academic-years', { method: 'POST', body: input, schoolId }),
    createTerm: (
      yearId: string,
      input: { name: string; sequence: number; startsOn: string; endsOn: string },
      schoolId?: string | null,
    ) => request<Term>(`/api/school/academic-years/${yearId}/terms`, { method: 'POST', body: input, schoolId }),
    getClasses: (schoolId?: string | null) => request<SchoolClass[]>('/api/school/classes', { schoolId }),
    createClass: (input: { name: string; level?: string; sortOrder: number }, schoolId?: string | null) =>
      request<SchoolClass>('/api/school/classes', { method: 'POST', body: input, schoolId }),
    createStream: (classId: string, input: { name: string; classTeacherMembershipId?: string | null }, schoolId?: string | null) =>
      request<Stream>(`/api/school/classes/${classId}/streams`, { method: 'POST', body: input, schoolId }),
    getLearningAreas: (schoolId?: string | null) =>
      request<LearningArea[]>('/api/school/learning-areas', { schoolId }),
    createLearningArea: (input: { code: string; name: string }, schoolId?: string | null) =>
      request<LearningArea>('/api/school/learning-areas', { method: 'POST', body: input, schoolId }),

    // Guardians
    getGuardians: (schoolId?: string | null) => request<Guardian[]>('/api/school/guardians', { schoolId }),
    createGuardian: (
      input: { firstName: string; lastName: string; phone?: string; email?: string; relationship: string },
      schoolId?: string | null,
    ) => request<Guardian>('/api/school/guardians', { method: 'POST', body: input, schoolId }),
    linkGuardian: (
      learnerId: string,
      input: { guardianId: string; relationship: string; isPrimary: boolean; canPickup: boolean },
      schoolId?: string | null,
    ) => request<LinkedLearner>(`/api/school/learners/${learnerId}/guardians`, { method: 'POST', body: input, schoolId }),

    // Assessments
    getAssessments: (schoolId?: string | null, termId?: string, classId?: string) => {
      const params = new URLSearchParams();
      if (termId) params.set('termId', termId);
      if (classId) params.set('classId', classId);
      const query = params.toString();
      return request<Assessment[]>(`/api/school/assessments${query ? `?${query}` : ''}`, { schoolId });
    },
    getAssessment: (id: string, schoolId?: string | null) =>
      request<AssessmentDetail>(`/api/school/assessments/${id}`, { schoolId }),
    createAssessment: (
      input: {
        termId: string;
        classId: string;
        streamId?: string | null;
        learningAreaId: string;
        name: string;
        assessmentType: string;
        maxScore: number;
      },
      schoolId?: string | null,
    ) => request<Assessment>('/api/school/assessments', { method: 'POST', body: input, schoolId }),
    recordAssessmentResults: (id: string, results: ResultInput[], schoolId?: string | null) =>
      request<AssessmentDetail>(`/api/school/assessments/${id}/results`, {
        method: 'PUT',
        body: { results },
        schoolId,
      }),
    submitAssessment: (id: string, schoolId?: string | null) =>
      request<Assessment>(`/api/school/assessments/${id}/submit`, { method: 'POST', schoolId }),
    approveAssessment: (id: string, schoolId?: string | null) =>
      request<Assessment>(`/api/school/assessments/${id}/approve`, { method: 'POST', schoolId }),
    publishAssessment: (id: string, schoolId?: string | null) =>
      request<Assessment>(`/api/school/assessments/${id}/publish`, { method: 'POST', schoolId }),

    // Staff
    getStaff: (schoolId?: string | null) => request<StaffMember[]>('/api/school/staff', { schoolId }),
    inviteStaff: (
      input: { email: string; displayName: string; roleCode: string },
      schoolId?: string | null,
    ) => request<InviteStaffResult>('/api/school/staff', { method: 'POST', body: input, schoolId }),
    changeStaffRole: (membershipId: string, roleCode: string, schoolId?: string | null) =>
      request<StaffMember>(`/api/school/staff/${membershipId}/role`, {
        method: 'PUT',
        body: { roleCode },
        schoolId,
      }),
    changeStaffStatus: (membershipId: string, status: 'ACTIVE' | 'SUSPENDED', schoolId?: string | null) =>
      request<StaffMember>(`/api/school/staff/${membershipId}/status`, {
        method: 'PUT',
        body: { status },
        schoolId,
      }),

    // Fees and payments
    getFeeItems: (schoolId?: string | null) => request<FeeItem[]>('/api/school/fee-items', { schoolId }),
    createFeeItem: (input: { name: string; amount: number }, schoolId?: string | null) =>
      request<FeeItem>('/api/school/fee-items', { method: 'POST', body: input, schoolId }),
    createCharge: (
      input: { learnerId: string; termId?: string | null; feeItemId?: string | null; description: string; amount: number },
      schoolId?: string | null,
    ) => request<FeeCharge>('/api/school/fee-charges', { method: 'POST', body: input, schoolId }),
    getStatement: (learnerId: string, schoolId?: string | null) =>
      request<FeeStatement>(`/api/school/learners/${learnerId}/statement`, { schoolId }),
    recordPayment: (
      input: { learnerId: string; amount: number; method: string; reference?: string },
      schoolId?: string | null,
    ) => request<Receipt>('/api/school/payments', { method: 'POST', body: input, schoolId }),
    getPayments: (schoolId?: string | null) => request<Receipt[]>('/api/school/payments', { schoolId }),

    // Attendance
    getAttendance: (date: string, schoolId?: string | null) =>
      request<AttendanceDay>(`/api/school/attendance?date=${encodeURIComponent(date)}`, { schoolId }),
    recordAttendance: (
      date: string,
      entries: { learnerId: string; status: string; note?: string | null }[],
      schoolId?: string | null,
    ) =>
      request<AttendanceDay>('/api/school/attendance', {
        method: 'POST',
        body: { date, entries },
        schoolId,
      }),

    // Report cards
    getReportCard: (learnerId: string, termId: string, schoolId?: string | null) =>
      request<ReportCard>(
        `/api/school/learners/${learnerId}/report-card?termId=${encodeURIComponent(termId)}`,
        { schoolId },
      ),
  };
}

export type ApiClient = ReturnType<typeof createApiClient>;

export const PLATFORM_ROLE_LABELS: Record<string, string> = {
  OWNER: 'Owner',
  SUPER_ADMIN: 'Super Admin',
  PLATFORM_SUPPORT: 'Platform Support',
};

/** True for roles allowed to change schools and plans. */
export function canManagePlatform(role: string | null): boolean {
  return role === 'OWNER' || role === 'SUPER_ADMIN';
}

export function formatKes(amount: number): string {
  return new Intl.NumberFormat('en-KE', {
    style: 'currency',
    currency: 'KES',
    maximumFractionDigits: 0,
  }).format(amount);
}

export function slugifySchoolName(name: string): string {
  return name
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 60)
    .replace(/-+$/g, '');
}
