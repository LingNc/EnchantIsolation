#!/usr/bin/env bash
set -euo pipefail

# 基础路径配置
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}" )" && pwd)"
BUILD_DIR="$ROOT_DIR/build"

# EnchantIsolation 项目结构配置
PLUGIN_MODULE="$ROOT_DIR/plugin"
PLUGIN_POM="$PLUGIN_MODULE/pom.xml"

# 清理并初始化构建目录
rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR"

# ---------------------------------------------------------
# 1. 提取版本号及构建标识 (分支名 + 短哈希)
# ---------------------------------------------------------

# 提取 Maven 版本号
if [[ -f "$PLUGIN_POM" ]]; then
  VERSION="$(grep -m 1 -oP '(?<=<version>).*?(?=</version>)' "$PLUGIN_POM" 2>/dev/null || true)"
else
  echo "警告: 未找到 plugin/pom.xml。"
  VERSION=""
fi

if [[ -z "$VERSION" ]]; then
  VERSION="unversioned"
  echo "无法检测到版本号，将使用 'unversioned'。"
fi

# 获取 Git 构建标识
GIT_BRANCH=$(git rev-parse --abbrev-ref HEAD 2>/dev/null | sed 's/\//-/g' || echo "unknown")
GIT_HASH=$(git rev-parse --short HEAD 2>/dev/null || echo "nohash")
BUILD_ID="${GIT_BRANCH}_${GIT_HASH}"

echo "检测到项目版本: $VERSION"
echo "构建标识: $BUILD_ID"

# ---------------------------------------------------------
# 2. 构建插件 (Plugin)
# ---------------------------------------------------------
echo "正在构建插件..."
( cd "$PLUGIN_MODULE" && mvn -q -DskipTests package )

# 根据 Maven 约定构造预期的 Jar 包路径
EXPECTED_JAR_NAME="enchantisolation-${VERSION}.jar"
UNSHADED_JAR_PATH="$PLUGIN_MODULE/target/$EXPECTED_JAR_NAME"

# 优先使用未着色的 jar (original-*) 以保持依赖项不在最终构件中
if [[ ! -f "$UNSHADED_JAR_PATH" ]]; then
  UNSHADED_JAR_PATH=$(find "$PLUGIN_MODULE/target" -maxdepth 1 -name "original-*.jar" | head -n 1 || true)
fi

# 如果失败，则退而求其次使用任何找到的 jar
if [[ -z "$UNSHADED_JAR_PATH" || ! -f "$UNSHADED_JAR_PATH" ]]; then
  UNSHADED_JAR_PATH=$(find "$PLUGIN_MODULE/target" -maxdepth 1 -name "*.jar" ! -name "original-*" | head -n 1 || true)
fi

if [[ -z "$UNSHADED_JAR_PATH" || ! -f "$UNSHADED_JAR_PATH" ]]; then
  echo "错误: 在 $PLUGIN_MODULE/target/ 中未找到插件 Jar 包" >&2
  exit 1
fi

# 定义最终插件文件名：版本号_分支名_短哈希
PLUGIN_FINAL_NAME="EnchantIsolation_Plugin_${VERSION}_${BUILD_ID}.jar"
cp "$UNSHADED_JAR_PATH" "$BUILD_DIR/$PLUGIN_FINAL_NAME"

# ---------------------------------------------------------
# 3. 构建总结
# ---------------------------------------------------------
echo "------------------------------------------------"
echo "构建完成。输出文件位于 build/ 目录:"
echo " - 插件文件:   $PLUGIN_FINAL_NAME"
echo "------------------------------------------------"
