<template>
  <div class="page-container">
    <div class="page-head">
      <h2>My addresses</h2>
      <el-button type="primary" :icon="Plus" @click="openDialog()">Add address</el-button>
    </div>

    <el-row :gutter="16" v-loading="loading">
      <el-col v-for="a in addresses" :key="a.id" :xs="24" :sm="12" :md="8">
        <el-card class="address-card">
          <div class="address-top">
            <b>{{ a.receiver }}</b>
            <span class="muted">{{ a.phone }}</span>
            <el-tag v-if="a.isDefault === 1" type="success" size="small">default</el-tag>
          </div>
          <p class="muted address-text">
            {{ a.province }} {{ a.city }} {{ a.district }} {{ a.detailAddress }}
          </p>
          <div class="address-actions">
            <el-button v-if="a.isDefault !== 1" link type="primary" @click="onSetDefault(a)">
              Set default
            </el-button>
            <el-button link type="primary" @click="openDialog(a)">Edit</el-button>
            <el-button link type="danger" @click="onDelete(a)">Delete</el-button>
          </div>
        </el-card>
      </el-col>
    </el-row>
    <el-empty v-if="!loading && addresses.length === 0" description="No addresses yet" />

    <el-dialog v-model="dialogVisible" :title="editing ? 'Edit address' : 'Add address'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="110px">
        <el-form-item label="Receiver" prop="receiver">
          <el-input v-model="form.receiver" />
        </el-form-item>
        <el-form-item label="Phone" prop="phone">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item label="Province" prop="province">
          <el-input v-model="form.province" />
        </el-form-item>
        <el-form-item label="City" prop="city">
          <el-input v-model="form.city" />
        </el-form-item>
        <el-form-item label="District" prop="district">
          <el-input v-model="form.district" />
        </el-form-item>
        <el-form-item label="Detail" prop="detailAddress">
          <el-input v-model="form.detailAddress" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="Default">
          <el-switch v-model="form.isDefault" :active-value="1" :inactive-value="0" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">Cancel</el-button>
        <el-button type="primary" :loading="saving" @click="save">Save</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { fetchAddresses, createAddress, updateAddress, deleteAddress, setDefaultAddress } from '../api/address'

const addresses = ref([])
const loading = ref(false)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const formRef = ref()

const emptyForm = () => ({
  receiver: '', phone: '', province: '', city: '', district: '', detailAddress: '', isDefault: 0
})
const form = ref(emptyForm())

const required = (msg) => [{ required: true, message: msg, trigger: 'blur' }]
const rules = {
  receiver: required('Please enter the receiver name'),
  phone: required('Please enter the phone number'),
  province: required('Please enter the province'),
  city: required('Please enter the city'),
  district: required('Please enter the district'),
  detailAddress: required('Please enter the detailed address')
}

async function load() {
  loading.value = true
  try {
    addresses.value = await fetchAddresses()
  } finally {
    loading.value = false
  }
}

function openDialog(address) {
  editing.value = address ?? null
  form.value = address ? { ...address } : emptyForm()
  dialogVisible.value = true
}

async function save() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (editing.value) {
      await updateAddress(editing.value.id, form.value)
    } else {
      await createAddress(form.value)
    }
    ElMessage.success('Saved')
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function onDelete(address) {
  await ElMessageBox.confirm('Delete this address?', 'Confirm', { type: 'warning' })
  await deleteAddress(address.id)
  ElMessage.success('Deleted')
  await load()
}

async function onSetDefault(address) {
  await setDefaultAddress(address.id)
  ElMessage.success('Default address updated')
  await load()
}

onMounted(load)
</script>

<style scoped>
.page-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.address-card {
  margin-bottom: 16px;
}
.address-top {
  display: flex;
  align-items: center;
  gap: 10px;
}
.address-text {
  min-height: 40px;
  margin: 10px 0;
}
.muted {
  color: #909399;
}
.address-actions {
  display: flex;
  justify-content: flex-end;
}
</style>
