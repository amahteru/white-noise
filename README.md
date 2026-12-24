# White Noise

用于播放背景白噪音的 Android 应用程序。

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](./LICENSE)
![Android SDK](https://img.shields.io/badge/Android%20SDK-34+-3DDC84?logo=android&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-4285F4?logo=android&logoColor=white)

## 功能

- **20 种声音**：黑、深棕、棕、粉、白、蓝、紫、绿、灰 9 种颜色噪音，以及天鹅绒噪音、海浪、双耳节拍、等时音、冥想频率、子宫环境、风声、飞机机舱、心跳、雨声、营火 11 种声音。全部实时合成，切换时平滑过渡，各声音的响度经过统一。
- **后台播放**：在后台或熄屏时持续播放。来电时自动静音，通话结束后恢复声音；拔出耳机时暂停，5 分钟内重新连接会自动恢复。
- **定时关闭**：按倒计时或指定时刻停止播放，结束前一分钟逐渐降低音量。
- **每日定时关闭**：按星期设置每天自动停止播放的时间。
- **音频调节**：音量、左右耳平衡，以及声音左右缓慢移动的环绕效果。
- **外观**：跟随系统、浅色或深色，使用系统动态配色。
- **快捷设置磁贴**：在系统快捷设置面板中播放或暂停。
- **状态记忆**：记住上次使用的声音和各项设置，定时器在应用重启后继续计时。

## 安装

访问项目的 [GitHub Actions](https://github.com/amahteru/white-noise/actions) 页面，点击最新一次成功的构建，在页面底部的 Artifacts 中下载 `WhiteNoise-<版本>.apk`，然后在 Android 设备上安装。

## 使用

- **播放**：在“颜色”或“其他”标签页选择声音，点击右下角的播放按钮开始或暂停。
- **定时关闭**：在“设置”页拖动“倒计时长”滑块后点击“开始”，或点击“指定时间关闭”右侧的“设定时间”选择结束时刻，确定后立即开始计时。
- **每日定时关闭**：在“设置”页打开“启用每日定时关闭”，再选择关闭时间和星期。
- **磁贴**：在系统快捷设置面板的编辑界面中添加“白噪音”磁贴。

## 协议

本项目采用 [MIT 许可证](./LICENSE) 开源。
