export interface Profile {
  username: string; displayName: string; role: string; permissions: string[]
  allBranches: boolean; sedeId: number; sedeName: string; employeeId: number | null
}
export interface Branch { id: number; name: string; address: string; hoursOfOperation: string; active: boolean }
export interface Role { id: number; name: string; permissionsCsv: string; allBranches: boolean; systemRole: boolean; active: boolean }
export interface CashTx {
  id: number; sedeId: number; type: 'INFLOW' | 'OUTFLOW'; amount: number; paymentMethod: string; category: string
  description: string | null; transactionDate: string; createdAt: string; createdBy: string; status: 'ACTIVE' | 'ANNULLED'
}
export interface DailySummary {
  date: string; totalInflow: number; totalOutflow: number; net: number; cashInDrawer: number; movements: number
  byMethod: { method: string; inflow: number; outflow: number; net: number }[]
}
export interface Patient {
  id: number; dni: string; firstName: string; lastName: string; phone: string | null; birthDate: string | null
  diagnosis: string | null; branchId: number; enabledForTreatment: boolean; hasDebtBlock: boolean; createdAt: string
}
export interface PatientView { id: number; dni: string; fullName: string; branchId: number; enabled: boolean; debtBlock: boolean }
export interface Installment {
  id: number; number: number; amount: number; paidAmount: number; remaining: number; dueDate: string
  initialPayment: boolean; status: string; overdue: boolean; payments: { id: number; amount: number; date: string; method: string }[]
}
export interface Sale {
  id: number; patientId: number; patientName: string; patientDni: string; sedeId: number; packageName: string; sessions: number
  saleDate: string; basePrice: number; igvAmount: number; discountAmount: number; total: number; paid: number; balance: number
  status: 'PENDING' | 'PAID' | 'ANNULLED'; referrerId: number | null; createdBy: string; installments: Installment[]
}
export interface Referrer { id: number; name: string; type: 'PROMOTOR' | 'MEDICO'; paymentInfo: string; defaultCommissionAmount: number; active: boolean }
export interface CommissionRow {
  id: number; referrerId: number; referrerName: string; referrerType: string; paymentInfo: string; saleId: number | null
  patientName: string | null; sedeId: number; amount: number; date: string; status: string; cashTransactionId: number | null
}
export interface FixedExpense {
  id: number; sedeId: number; category: string; description: string; amount: number; period: string; paid: boolean
  paidAt: string | null; status: string
}
export interface AgendaItem {
  id: number; patientId: number; patientName: string; patientDni: string; therapistId: number | null; therapistName: string | null
  branchId: number; startsAt: string; durationMin: number; status: string; blockReason: string | null; notes: string | null
}
export interface StaffView { id: number; fullName: string; employeeType: string; branchId: number; active: boolean }
export interface EmployeeRow {
  id: number; idNumber: string; firstName: string; lastName: string; fullName: string; phone: string; email: string; address: string
  contractType: string; employeeType: string; scheduleLabel: string; roleId: number; roleName: string; branchId: number; branchName: string
  specializations: string[]; specializationIds: number[]; hasCertificate: boolean; active: boolean; username: string | null
}
export interface ShiftRow {
  id: number; employeeId: number; employeeName: string; employeeType: string; branchId: number; branchName: string
  days: string[]; startTime: string; endTime: string
}
export interface AttendanceRow {
  id: number; employeeId: number; employeeName: string; employeeType: string; branchId: number; branchName: string; workDate: string
  clockIn: string | null; clockOut: string | null; workedMinutes: number; tardinessMinutes: number; registrationMethod: string
  justification: string | null; compensationMinutes: number; hourBankBalance: number | null
}
export interface TodayRow {
  employeeId: number; employeeName: string; employeeType: string; branchName: string; shift: string; status: string
  clockIn: string | null; clockOut: string | null; tardinessMinutes: number
}
export interface ExceptionRow {
  id: number; kind: string; employeeId: number; employeeName: string; employeeType: string; reason: string; startDate: string
  endDate: string; committedHours: number | null; observations: string | null; approvalStatus: string; effectiveStatus: string; days: number
}
export interface MonthlyStats {
  id: number; year: number; month: number; totalPatients: number; totalPackagesSold: number; totalIncome: number; totalIgv: number
  totalDiscounts: number; totalCommissionsPaid: number; totalFixedExpenses: number; netIncome: number; peakDay: number | null
  generatedAt: string; generatedBy: string
}
export interface DayPoint { date: string; income: number; sales: number; newPatients: number }
export interface Analytics {
  series: DayPoint[]; peaks: DayPoint[]; lows: DayPoint[]; byWeekday: { day: string; avgIncome: number; avgSales: number }[]
  totalIncome: number; totalSales: number; totalNewPatients: number; avgDailyIncome: number
}
export interface BranchTotal { sedeId: number; sedeName: string; inflow: number; outflow: number; sales: number }
export interface Dashboard {
  incomeToday: number; outflowToday: number; salesToday: number; incomeMonth: number; incomeLastMonthSamePeriod: number
  salesMonth: number; newPatientsMonth: number; outstandingDebt: number; last14: DayPoint[]; branchesMonth: BranchTotal[]
}
export interface ActivityItem { kind: string; sedeId: number | null; title: string; detail: string; at: string }
