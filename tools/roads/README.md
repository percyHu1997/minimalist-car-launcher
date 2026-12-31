# 路网数据与制包

地图数据 © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright)。原始数据和本项目衍生路网数据库按照 [Open Database License 1.0](https://opendatacommons.org/licenses/odbl/1-0/) 提供。数据文件在源码包和 APK 内的 `assets/roads/` 中，独立于应用程序代码。数据存在缺漏和时效差异，市界仅用于匹配，图中不绘制边界。

## 来源与重建

本版使用 [OpenStreetMap France 区域提取](https://download.openstreetmap.fr/extracts/asia/china/) 与 [Mapsforge](https://download.mapsforge.org/) 的台湾地区数据。上游会更新，原始输入的 SHA-256 见 [inputs.sha256](inputs.sha256)。边界来自 [DataV 地理小工具](https://datav.aliyun.com/portal/school/atlas/area_selector)、[taiwan-atlas](https://www.npmjs.com/package/taiwan-atlas) 以及三沙市的 OSM 补充数据。taiwan-atlas 许可见同目录文件。制包时将 DataV 的边界近似转换到 WGS84 并简化。区划变动、海岛数据缺失、简化误差和 GPS 漂移都可能影响地名匹配。

APK 已含制好的地图，日常应用构建无需重新制图。下列命令只用于在独立制包目录重建全国版。需准备 Node.js、Python、JDK 以及 Mapsforge 0.25.0 的 mapsforge-core、mapsforge-map、mapsforge-map-reader 三个 JAR，放在当前目录。只使用本机自行生成的缓存。

```sh
set -e
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
npm ci --ignore-scripts
.venv/bin/python areas.py
node convert.cjs
node taiwan.cjs
.venv/bin/python -c 'from pipeline import fetch; fetch("hainan")'
.venv/bin/python extract23.py hainan
.venv/bin/python pack.py areas
WORKERS=4 STREAMS=2 .venv/bin/python pipeline.py
.venv/bin/python twfetch.py
javac -cp '*' TaiwanWays.java
java -Xmx1g -cp '.:*' TaiwanWays taiwan.map | .venv/bin/python twextract.py
.venv/bin/python pack.py maps taiwan
.venv/bin/python pack.py ../../app/src/main/assets/roads
```

分省并行处理，按地图区域独立打包。上游数据版本变化可能调整分类、区域数量或编号。重建后运行项目根目录 README 中的校验，再确认覆盖列表和实际包体。

## 数据结构

- `index.bin` 是 RDM6 城市索引，记录编号、名称、经纬度包围盒及投影参数。`编号_area.bin` 独立存储城市轮廓、区县名称和边界。
- `编号_0.bin` 是城区，`编号_1.bin` 是全市。每份独立压缩，按五级道路分组，坐标以半像素量化并差分编码。
- `catalog.tsv` 依次为内部编号、城市名、中心经纬度、两张图字节数、两张图路径数、全市图宽度（公里）、数据源代码（部分为内部编号）、下级区域数、数据分组、两张图最细层路径数。

| 道路 | 720p 线宽 | 基色 |
|---|---:|---|
| 高速公路 | 2.322 px | #333A45 |
| 高架、快速路 | 2.106 px | #333A45 |
| 普通主干道、国道 | 1.4256 px | #252B35 |
| 普通省道 | 1.134 px | #1E242C |
| 次干道 | 0.8208 px | #161B21 |

优先依据道路类型和高架、快速路属性归类，其次参考道路编号与名称。道路等级随源数据标注而异。不会展示所有乡道、小区道路、建筑、道路名或兴趣点。

制包时按各幅画面内的次干道路段长度从长到短排序，保留累计长度最接近原来一半的完整路段。第六级县乡连接线不入包。
