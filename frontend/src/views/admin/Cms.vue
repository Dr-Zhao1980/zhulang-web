<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  adminListArticles,
  adminSaveArticle,
  adminDeleteArticle,
  adminListBanners,
  adminSaveBanner
} from '@/api/cms'

const activeTab = ref('articles')
const articles = ref<any[]>([])
const banners = ref<any[]>([])
const articleDialog = ref(false)
const bannerDialog = ref(false)
const articleForm = ref({
  id: null as number | null,
  title: '',
  slug: '',
  summary: '',
  content: '',
  category: 'news',
  published: 1
})
const bannerForm = ref({
  id: null as number | null,
  title: '',
  imageUrl: '',
  linkUrl: '',
  sortOrder: 0,
  enabled: 1
})

async function loadArticles() {
  const res: any = await adminListArticles()
  articles.value = res.data || []
}

async function loadBanners() {
  const res: any = await adminListBanners()
  banners.value = res.data || []
}

async function loadAll() {
  await Promise.all([loadArticles(), loadBanners()])
}

function openArticleForm(row?: any) {
  if (row) {
    articleForm.value = { ...row, published: row.published ?? 0 }
  } else {
    articleForm.value = { id: null, title: '', slug: '', summary: '', content: '', category: 'news', published: 1 }
  }
  articleDialog.value = true
}

async function saveArticle() {
  await adminSaveArticle(articleForm.value)
  ElMessage.success('文章已保存')
  articleDialog.value = false
  loadArticles()
}

async function removeArticle(id: number) {
  await ElMessageBox.confirm('确定删除该文章？', '提示', { type: 'warning' })
  await adminDeleteArticle(id)
  ElMessage.success('已删除')
  loadArticles()
}

function openBannerForm(row?: any) {
  if (row) {
    bannerForm.value = { ...row }
  } else {
    bannerForm.value = { id: null, title: '', imageUrl: '', linkUrl: '', sortOrder: 0, enabled: 1 }
  }
  bannerDialog.value = true
}

async function saveBanner() {
  await adminSaveBanner(bannerForm.value)
  ElMessage.success('轮播已保存')
  bannerDialog.value = false
  loadBanners()
}

onMounted(loadAll)
</script>

<template>
  <el-card class="page-card">
    <div class="page-toolbar">
      <div>
        <h2>内容管理</h2>
        <p class="desc">管理官网文章、轮播图等公开内容</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" style="margin-top:12px">
      <el-tab-pane label="文章" name="articles">
        <div class="page-toolbar" style="margin-bottom:12px">
          <span />
          <el-button type="primary" @click="openArticleForm()">新建文章</el-button>
        </div>

        <div class="table-responsive desktop-table">
          <el-table :data="articles">
            <el-table-column prop="title" label="标题" min-width="180" />
            <el-table-column prop="category" label="分类" width="100" />
            <el-table-column label="发布" width="80">
              <template #default="{ row }">
                <el-tag :type="row.published ? 'success' : 'info'" size="small">{{ row.published ? '已发布' : '草稿' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="创建时间" width="170" />
            <el-table-column label="操作" width="160" fixed="right">
              <template #default="{ row }">
                <el-button size="small" @click="openArticleForm(row)">编辑</el-button>
                <el-button size="small" type="danger" @click="removeArticle(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="mobile-list">
          <div v-for="row in articles" :key="row.id" class="mobile-card">
            <div class="mobile-card-head">
              <span class="mobile-card-title">{{ row.title }}</span>
              <el-tag :type="row.published ? 'success' : 'info'" size="small">{{ row.published ? '已发布' : '草稿' }}</el-tag>
            </div>
            <div class="mobile-card-meta">{{ row.category }}</div>
            <div class="mobile-card-actions">
              <el-button size="small" @click="openArticleForm(row)">编辑</el-button>
              <el-button size="small" type="danger" plain @click="removeArticle(row.id)">删除</el-button>
            </div>
          </div>
          <el-empty v-if="!articles.length" description="暂无文章" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="轮播" name="banners">
        <div class="page-toolbar" style="margin-bottom:12px">
          <span />
          <el-button type="primary" @click="openBannerForm()">新建轮播</el-button>
        </div>

        <div class="table-responsive desktop-table">
          <el-table :data="banners">
            <el-table-column prop="title" label="标题" min-width="160" />
            <el-table-column prop="imageUrl" label="图片URL" min-width="200" show-overflow-tooltip />
            <el-table-column prop="sortOrder" label="排序" width="70" />
            <el-table-column label="启用" width="80">
              <template #default="{ row }">
                <el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{ row.enabled ? '是' : '否' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="100" fixed="right">
              <template #default="{ row }">
                <el-button size="small" @click="openBannerForm(row)">编辑</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>

        <div class="mobile-list">
          <div v-for="row in banners" :key="row.id" class="mobile-card">
            <div class="mobile-card-head">
              <span class="mobile-card-title">{{ row.title }}</span>
              <el-tag :type="row.enabled ? 'success' : 'info'" size="small">{{ row.enabled ? '启用' : '禁用' }}</el-tag>
            </div>
            <el-button size="small" @click="openBannerForm(row)">编辑</el-button>
          </div>
          <el-empty v-if="!banners.length" description="暂无轮播" />
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="articleDialog" :title="articleForm.id ? '编辑文章' : '新建文章'" width="640px">
      <el-form label-position="top">
        <el-form-item label="标题"><el-input v-model="articleForm.title" /></el-form-item>
        <el-form-item label="Slug"><el-input v-model="articleForm.slug" placeholder="url 标识，如 review-2026" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="articleForm.category">
            <el-option label="新闻" value="news" />
            <el-option label="活动" value="activity" />
          </el-select>
        </el-form-item>
        <el-form-item label="摘要"><el-input v-model="articleForm.summary" type="textarea" :rows="2" /></el-form-item>
        <el-form-item label="正文"><el-input v-model="articleForm.content" type="textarea" :rows="6" /></el-form-item>
        <el-form-item label="发布">
          <el-switch v-model="articleForm.published" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="articleDialog = false">取消</el-button>
        <el-button type="primary" @click="saveArticle">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="bannerDialog" :title="bannerForm.id ? '编辑轮播' : '新建轮播'" width="560px">
      <el-form label-position="top">
        <el-form-item label="标题"><el-input v-model="bannerForm.title" /></el-form-item>
        <el-form-item label="图片URL"><el-input v-model="bannerForm.imageUrl" /></el-form-item>
        <el-form-item label="链接"><el-input v-model="bannerForm.linkUrl" placeholder="/about" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="bannerForm.sortOrder" :min="0" /></el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="bannerForm.enabled" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bannerDialog = false">取消</el-button>
        <el-button type="primary" @click="saveBanner">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.desc { color: var(--zl-text-muted); font-size: 14px; margin-top: 4px; font-weight: normal; }
.page-toolbar h2 { margin: 0; }
</style>
