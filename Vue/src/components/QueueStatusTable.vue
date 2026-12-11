<script setup>
import { ChevronRight } from 'lucide-vue-next';

const props = defineProps({
  items: {
    type: Array,
    required: true,
  },
  clickable: {
    type: Boolean,
    default: false,
  },
  showPatientName: {
    type: Boolean,
    default: false,
  },
});

const emit = defineEmits(['select']);

function handleRowClick(row) {
  if (props.clickable) {
    emit('select', row);
  }
}

function getQueueNumber(row, index) {
  const raw =
    row?.queueNumber ??
    row?.queuePosition ??
    row?.position ??
    row?.orderNumber ??
    row?.order ??
    row?.sequence;

  if (raw === null || raw === undefined || raw === '') {
    return String(index + 1);
  }
  return String(raw);
}

function getTicketNumber(row) {
  const raw = row?.ticketNumber ?? row?.number ?? row?.ticketCode ?? row?.code ?? row?.id;
  if (raw === null || raw === undefined || raw === '') {
    return '';
  }
  return String(raw);
}

function getPatientName(row) {
  const raw = row?.name ?? row?.patientName ?? row?.visitorName;
  if (raw === null || raw === undefined || raw === '') {
    return '';
  }
  return String(raw);
}

function getCtasLevel(row) {
  const raw =
    row?.levelCTAS ??
    row?.levelCtas ??
    row?.ctasLevel ??
    row?.ctas ??
    row?.triageLevel ??
    row?.priorityLevel ??
    row?.level ??
    row?.priority;

  if (raw === null || raw === undefined || raw === '') {
    return '';
  }
  if (typeof raw === 'object') {
    const nested = raw.level ?? raw.code ?? raw.name ?? raw.id;
    return nested === null || nested === undefined ? '' : String(nested);
  }
  return String(raw);
}

function getRoomNumber(row) {
  const raw =
    row?.officeNumber ??
    row?.roomNumber ??
    row?.room ??
    row?.cabinetNumber ??
    row?.cabinet ??
    row?.office ??
    row?.windowNumber ??
    row?.window;

  if (raw === null || raw === undefined || raw === '') {
    return '';
  }
  if (typeof raw === 'object') {
    const nested = raw.number ?? raw.roomNumber ?? raw.name ?? raw.id;
    return nested === null || nested === undefined ? '' : String(nested);
  }
  return String(raw);
}

function getState(row) {
  const raw = row?.state ?? row?.status ?? row?.ticketState ?? row?.ticketStatus;
  if (raw === null || raw === undefined || raw === '') {
    return '';
  }
  return String(raw);
}

function getStateClass(value) {
  if (!value) {
    return 'text-slate-900';
  }
  const upper = value.toUpperCase();
  if (/(INTHEDOCTOROFFICE|SERVED|DONE|COMPLETED|ACTIVE|READY|FINISHED)/.test(upper)) {
    return 'text-emerald-700 font-medium';
  }
  if (/(INVITED|CALL|PROGRESS|SERVING)/.test(upper)) {
    return 'text-blue-900 font-semibold';
  }
  if (/(INLINE|WAIT|PENDING|QUEUED)/.test(upper)) {
    return 'text-amber-700 font-medium';
  }
  if (/(CANCEL|ERROR|EXPIRED|MISSED)/.test(upper)) {
    return 'text-red-700 font-medium';
  }
  return 'text-slate-900 font-medium';
}
</script>

<template>
  <div class="bg-white border border-slate-200 rounded-md overflow-hidden">
    <div class="overflow-x-auto">
      <table class="w-full border-collapse text-left">
        <thead>
          <tr class="bg-slate-50 border-b border-slate-200">
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              Queue Number
            </th>
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              Ticket Number
            </th>
            <th
              v-if="showPatientName"
              scope="col"
              class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap"
            >
              Patient
            </th>
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              Level CTAS
            </th>
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              Room Number
            </th>
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              State
            </th>
            <th v-if="clickable" scope="col" class="px-5 py-3 text-xs font-medium text-slate-500">
              <span class="sr-only">Action</span>
            </th>
          </tr>
        </thead>
        <tbody class="divide-y divide-slate-200">
          <tr
            v-for="(row, index) in items"
            :key="row.id ?? row.ticketNumber ?? index"
            class="h-11 transition-colors duration-150"
            :class="
              clickable
                ? 'hover:bg-slate-50 cursor-pointer focus-visible:outline-2 focus-visible:outline-inset focus-visible:outline-blue-900'
                : 'hover:bg-slate-50'
            "
            :tabindex="clickable ? 0 : undefined"
            :role="clickable ? 'button' : undefined"
            @click="handleRowClick(row)"
            @keydown.enter.prevent="handleRowClick(row)"
            @keydown.space.prevent="handleRowClick(row)"
          >
            <td class="px-5 py-2.5 text-sm font-mono tabular-nums text-slate-900 whitespace-nowrap">
              {{ getQueueNumber(row, index) }}
            </td>
            <td
              class="px-5 py-2.5 text-sm font-mono tabular-nums font-medium text-slate-900 whitespace-nowrap"
            >
              {{ getTicketNumber(row) }}
            </td>
            <td
              v-if="showPatientName"
              class="px-5 py-2.5 text-sm font-medium text-slate-900 whitespace-nowrap"
            >
              {{ getPatientName(row) }}
            </td>
            <td class="px-5 py-2.5 text-sm font-mono tabular-nums text-slate-900 whitespace-nowrap">
              {{ getCtasLevel(row) }}
            </td>
            <td class="px-5 py-2.5 text-sm font-mono tabular-nums text-slate-900 whitespace-nowrap">
              {{ getRoomNumber(row) }}
            </td>
            <td class="px-5 py-2.5 text-sm whitespace-nowrap" :class="getStateClass(getState(row))">
              {{ getState(row) }}
            </td>
            <td v-if="clickable" class="px-5 py-2.5 text-right whitespace-nowrap">
              <ChevronRight
                class="w-4 h-4 text-slate-400 inline-block shrink-0"
                :stroke-width="1.75"
              />
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>
