<template>
  <el-card class="page-card">
    <h2 class="page-title">人物贴系统</h2>
    <p class="desc">MVP 版本支持通过模板中心生成人物贴相关文件，完整可视化编辑将在第二阶段实现。</p>
    <el-button type="primary" round @click="$router.push('/template')">前往模板中心</el-button>
  </el-card>
</template>

<style scoped>
.page-title { color: var(--zl-primary); font-size: 20px; margin-bottom: 8px; }
.desc { color: var(--zl-text-muted); line-height: 1.7; margin-bottom: 16px; }
</style>
