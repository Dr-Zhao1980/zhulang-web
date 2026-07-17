<script setup lang="ts">
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

onMounted(() => {
  const target = auth.equipmentRole === 'ADMIN'
    ? '/equipment/admin'
    : auth.equipmentRole === 'LEADER'
      ? '/equipment/leader'
      : '/equipment/member'
  void router.replace(target)
})
</script>

<template>
  <el-skeleton :rows="4" animated />
</template>
