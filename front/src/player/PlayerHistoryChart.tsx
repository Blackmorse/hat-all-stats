import { Box, Paper, Typography, useTheme } from '@mui/material'
import { useTranslation } from 'react-i18next'
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { stringAgeFormatter } from '../common/Formatters'
import type { PlayerChartEntry } from '../rest/models/player/PlayerDetails'

interface Series {
    label: string
    value: (entry: PlayerChartEntry) => number | undefined
    color?: 'success' | 'primary'
    dash?: string
}

interface Props {
    title: string
    history: PlayerChartEntry[]
    series: Series[]
}

interface ChartPoint {
    age: number
    values: (number | undefined)[]
}

export default function PlayerHistoryChart({ title, history, series }: Props) {
    const { t, i18n } = useTranslation()
    const { palette } = useTheme()
    const ageLabel = t('table.age')
    const data: ChartPoint[] = history
        .map(entry => ({ age: entry.age, values: series.map(line => line.value(entry)) }))
        .filter(point => point.values.some(value => value !== undefined))
    const numberFormat = new Intl.NumberFormat(i18n.resolvedLanguage, { maximumFractionDigits: 2 })
    const axisFormat = new Intl.NumberFormat(i18n.resolvedLanguage, { notation: 'compact', maximumFractionDigits: 2 })
    const axisTick = { fill: palette.text.secondary, fontSize: 12 }

    return <Paper variant="outlined" sx={{ borderRadius: 2, px: 2, pt: 1.5, pb: 1, minWidth: 0 }}>
        <Typography component="h3" variant="subtitle1" sx={{ fontWeight: 600 }}>{title}</Typography>
        {data.length === 0 ? <Typography color="text.secondary" variant="body2" sx={{ py: 2 }}>
            {t('player.no_history')}
        </Typography> : <Box dir="ltr" sx={{ height: 230, minWidth: 0 }}>
            <ResponsiveContainer width="100%" height="100%" initialDimension={{ width: 280, height: 230 }}>
                <LineChart data={data} margin={{ top: 12, right: 16, bottom: 22, left: 0 }}
                    accessibilityLayer aria-label={`${title} · ${ageLabel}`}>
                    <CartesianGrid vertical={false} stroke={palette.divider} />
                    <XAxis dataKey="age" tick={axisTick} tickLine={false} minTickGap={16}
                        tickMargin={6} tickFormatter={stringAgeFormatter}
                        label={{ value: ageLabel, position: 'insideBottom', offset: -8, fill: palette.text.secondary, fontSize: 12 }} />
                    <YAxis width={48} tick={axisTick} tickLine={false} axisLine={false}
                        tickFormatter={value => axisFormat.format(value)} />
                    <Tooltip labelFormatter={age => `${ageLabel}: ${stringAgeFormatter(Number(age))}`}
                        formatter={value => typeof value === 'number' ? numberFormat.format(value) : value}
                        contentStyle={{ backgroundColor: palette.background.paper, borderColor: palette.divider }}
                        labelStyle={{ color: palette.text.primary, fontWeight: 600 }} />
                    {series.length > 1 && <Legend iconType="plainline" wrapperStyle={{ fontSize: '0.8125rem' }} />}
                    {series.map(({ label, color = 'success', dash }, index) => <Line
                        key={label} dataKey={(point: ChartPoint) => point.values[index]} name={label}
                        stroke={palette[color].main} strokeDasharray={dash} strokeWidth={2} connectNulls
                        dot={data.filter(point => point.values[index] !== undefined).length === 1 ? { r: 4 } : false}
                        activeDot={{ r: 5 }} isAnimationActive={false} />)}
                </LineChart>
            </ResponsiveContainer>
        </Box>}
    </Paper>
}
