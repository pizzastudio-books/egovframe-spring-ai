{{/* 공통 이름·라벨 헬퍼 */}}

{{- define "egov-springai.name" -}}
egov-springai
{{- end -}}

{{- define "egov-springai.fullname" -}}
{{- printf "%s-%s" .Release.Name "egov-springai" | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "egov-springai.chart" -}}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{/* 공통 라벨 */}}
{{- define "egov-springai.labels" -}}
helm.sh/chart: {{ include "egov-springai.chart" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
app.kubernetes.io/part-of: egov-springai
{{- end -}}

{{/* imagePullSecrets 블록 */}}
{{- define "egov-springai.imagePullSecrets" -}}
{{- with .Values.global.imagePullSecrets }}
imagePullSecrets:
{{ toYaml . | indent 2 }}
{{- end }}
{{- end -}}
