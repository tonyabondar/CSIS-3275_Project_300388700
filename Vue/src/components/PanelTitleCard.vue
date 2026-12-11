<script setup>
defineProps({
  title: {
    type: String,
    required: true,
  },
  subtitle: {
    type: String,
    default: '',
  },
});
</script>

<template>
  <section class="bg-white border border-slate-200 rounded-md px-6 py-6 md:px-8 md:py-7">
    <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
      <div>
        <h1 class="text-2xl md:text-3xl font-semibold tracking-tight text-slate-900 text-balance">
          {{ title }}
        </h1>
        <p v-if="subtitle" class="mt-1.5 text-sm text-slate-600 tabular-nums">
          {{ subtitle }}
        </p>
      </div>

      <div v-if="$slots.actions" class="flex items-center gap-3 shrink-0">
        <slot name="actions" />
      </div>
    </div>

    <div
      v-if="$slots.toolbar"
      class="mt-5 pt-5 border-t border-slate-200 flex flex-wrap items-center justify-between gap-3"
    >
      <slot name="toolbar" />
    </div>
  </section>
</template>
