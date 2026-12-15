import http from '@/utils/request'

/**
 * 上传商品图片，返回可直接用于 img src 的路径（形如 /uploads/xxx.jpg）。
 * 后端限制 jpg/jpeg/png/webp、单文件 5MB、单商品 5 张，文件名由服务端生成。
 */
export const uploadImage = (file: File) => {
  const formData = new FormData()
  formData.append('file', file)
  return http.post<string>('/files/upload', formData)
}
