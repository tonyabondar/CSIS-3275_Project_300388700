import { fetchAverageDoctorTime, fetchMaxDoctorTime } from '@/services/api';

export function calculateWaitMinutes(minutesPerPatient, queueLength) {
  const unitMinutes = Number(minutesPerPatient);
  const length = Number(queueLength);

  if (!Number.isFinite(unitMinutes) || unitMinutes < 0) {
    throw new Error('Invalid wait time value.');
  }
  if (!Number.isFinite(length) || length <= 0) {
    return 0;
  }

  return unitMinutes * length;
}

export async function estimateWaitTime(emergencyId, queueLength, options = {}) {
  const normalizedLength = Number(queueLength);
  if (!Number.isFinite(normalizedLength) || normalizedLength < 0) {
    throw new Error('Queue length must be a non-negative number.');
  }

  const averageData = await fetchAverageDoctorTime(emergencyId, options);
  const estimatedMinutes = calculateWaitMinutes(averageData.averageMinutes, normalizedLength);

  return {
    emergencyId: averageData.emergencyId,
    queueLength: normalizedLength,
    averageMinutes: averageData.averageMinutes,
    estimatedMinutes,
    startDate: averageData.startDate,
    endDate: averageData.endDate,
  };
}

export async function estimateMaxWaitTime(emergencyId, queueLength, options = {}) {
  const normalizedLength = Number(queueLength);
  if (!Number.isFinite(normalizedLength) || normalizedLength < 0) {
    throw new Error('Queue length must be a non-negative number.');
  }

  const maxData = await fetchMaxDoctorTime(emergencyId, options);
  const estimatedMinutes = calculateWaitMinutes(maxData.maxMinutes, normalizedLength);

  return {
    emergencyId: maxData.emergencyId,
    queueLength: normalizedLength,
    maxMinutes: maxData.maxMinutes,
    estimatedMinutes,
    startDate: maxData.startDate,
    endDate: maxData.endDate,
  };
}
