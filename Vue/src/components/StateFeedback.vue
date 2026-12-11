<script setup>
import { AlertCircle, Inbox, RefreshCw } from 'lucide-vue-next';

defineProps({
  state: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'error', 'empty'].includes(value),
  },
  title: {
    type: String,
    default: '',
  },
  message: {
    type: String,
    default: '',
  },
  actionLabel: {
    type: String,
    default: 'Retry',
  },
  rows: {
    type: Number,
    default: 4,
  },
});

const emit = defineEmits(['action']);
</script>

<template>
  <div
    v-if="state === 'loading'"
    class="bg-white border border-slate-200 rounded-md divide-y divide-slate-200"
    role="status"
    aria-label="Loading data"
  >
    <div
      v-for="row in rows"
      :key="row"
      class="px-6 py-4 flex items-center justify-between gap-4 animate-pulse"
    >
      <div class="flex items-center gap-4 w-full">
        <div class="h-4 w-12 bg-slate-200 rounded" />
        <div class="h-4 w-48 bg-slate-200 rounded" />
      </div>
      <div class="h-4 w-20 bg-slate-100 rounded shrink-0" />
    </div>
  </div>

  <div
    v-else-if="state === 'error'"
    class="bg-white border border-slate-200 rounded-md px-6 py-10 flex flex-col items-start gap-4"
    role="alert"
  >
    <div class="flex items-center gap-2.5 text-red-700">
      <AlertCircle class="w-5 h-5 shrink-0" :stroke-width="1.75" />
      <h2 class="font-display text-base font-semibold">
        {{ title || 'Unable to load data' }}
      </h2>
    </div>
    <p v-if="message" class="text-sm text-slate-600 max-w-2xl leading-relaxed break-words">
      {{ message }}
    </p>
    <button
      type="button"
      class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
      @click="emit('action')"
    >
      <RefreshCw class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
      <span>{{ actionLabel }}</span>
    </button>
  </div>

  <div
    v-else
    class="bg-white border border-slate-200 rounded-md px-6 py-12 flex flex-col items-start gap-3"
  >
    <div class="flex items-center gap-2.5 text-slate-700">
      <Inbox class="w-5 h-5 shrink-0" :stroke-width="1.75" />
      <h2 class="font-display text-base font-semibold text-slate-900">
        {{ title || 'No records found' }}
      </h2>
    </div>
    <p v-if="message" class="text-sm text-slate-600 max-w-xl leading-relaxed">
      {{ message }}
    </p>
    <button
      type="button"
      class="mt-2 inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
      @click="emit('action')"
    >
      <RefreshCw class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
      <span>{{ actionLabel }}</span>
    </button>
  </div>
</template>
