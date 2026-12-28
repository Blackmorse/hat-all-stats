import { Alert, Box, Paper, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import PlayerAvatar from '../common/elements/PlayerAvatar'
import Mappings from '../common/enums/Mappings'
import { ageFormatter, injuryFormatter, stringSalaryFormatter } from '../common/Formatters'
import TeamLink from '../common/links/TeamLink'
import ExecutableComponent from '../common/sections/HookExecutableComponent'
import { playerDetails } from '../rest/Client'
import type PlayerDetails from '../rest/models/player/PlayerDetails'
import PlayerHistoryChart from './PlayerHistoryChart'
import { PlayerSeasonTable, PlayerTransferTable } from './PlayerHistoryTables'
import type PlayerLevelDataProps from './PlayerLevelDataProps'

function PlayerProfile({ player, playerProps }: { player: PlayerDetails; playerProps: PlayerLevelDataProps }) {
    const { t, i18n } = useTranslation()
    const { age, position, speciality, experience, form, injuryLevel, tsi, salary } = player.currentPlayerCharacteristics
    const language = i18n.resolvedLanguage || 'en'
    const positionKey = Mappings.roleToTranslationMap.get(position)
    const characteristics: [string, ReactNode][] = [
        ['table.age', ageFormatter(age)],
        ['table.position', positionKey ? t(positionKey) : '—'],
    ]
    if (speciality != null) characteristics.push(['player.speciality', playerProps.specialityTranslation(language, speciality)])
    if (experience != null) characteristics.push(['player.experience', playerProps.skillLevelTranslation(language, experience)])
    if (form != null) characteristics.push(['player.form', playerProps.skillLevelTranslation(language, form)])
    characteristics.push(
        ['table.injury', injuryFormatter(injuryLevel)],
        ['table.tsi', stringSalaryFormatter(tsi)],
        ['table.salary', `${stringSalaryFormatter(salary, playerProps.currencyRate())} ${playerProps.currency()}`],
    )
    if (player.lastRecordedOn && playerProps.teamName()) {
        const lastClub = <TeamLink id={playerProps.teamId()} text={playerProps.teamName()} />
        characteristics.push(['hall_of_fame.last_club', lastClub])
    }

    return <Paper component="header" variant="outlined" sx={{ p: { xs: 2, sm: 3 }, borderRadius: 2 }}>
        <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 1.5 }}>
            <PlayerAvatar parts={player.avatar} scale={0.65} />
            <Box sx={{ minWidth: 0 }}>
                <Typography variant="overline" color="text.secondary">{t('player.player_details')}</Typography>
                <Typography component="h1" variant="h6" sx={{ lineHeight: 1.25, overflowWrap: 'anywhere' }}>
                    {player.firstName} {player.lastName}
                </Typography>
            </Box>
        </Stack>
        {player.lastRecordedOn && <Alert severity="info" sx={{ mb: 1.5 }}>
            {t('hall_of_fame.inactive', { date: player.lastRecordedOn })}
        </Alert>}
        <Box component="dl" sx={{ m: 0 }}>
            {characteristics.map(([label, value]) => <Box key={label} sx={{
                display: 'grid', gridTemplateColumns: 'minmax(0, 1fr) minmax(0, 1fr)', gap: 1.5,
                py: 0.75, overflowWrap: 'anywhere',
                '&:not(:last-child)': { borderBottom: 1, borderColor: 'divider' },
            }}>
                <Typography component="dt" variant="body2" color="text.secondary">{t(label)}</Typography>
                <Typography component="dd" variant="body2" sx={{ m: 0, textAlign: 'end', fontWeight: 600 }}>
                    {value}
                </Typography>
            </Box>)}
        </Box>
    </Paper>
}

export default function PlayerDetailsSection({ playerProps }: { playerProps: PlayerLevelDataProps }) {
    const { t } = useTranslation()
    const currency = playerProps.currency()
    const rate = playerProps.currencyRate()
    const tsiLabel = t('table.tsi')
    const salaryLabel = `${t('table.salary')} (${currency})`
    const ratingLabel = t('table.rating')

    return <Box sx={{
        my: 2,
        '& .blur': { position: 'static', height: 'auto', background: 'none' },
        '& .blur_loader': { position: 'static', transform: 'none' },
    }}>
        <ExecutableComponent<number, PlayerDetails, PlayerDetails | undefined>
            key={playerProps.playerId()}
            executeRequest={playerDetails}
            responseToState={response => response}
            initialRequest={playerProps.playerId()}
            content={({ currentState: player }) => player ? <Stack spacing={2.5}>
                <Box sx={{
                    display: 'grid', gap: 2.5, alignItems: 'start',
                    gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: '19rem minmax(0, 1fr)' },
                }}>
                    <PlayerProfile player={player} playerProps={playerProps} />
                    <PlayerSeasonTable stats={player.playerSeasonStats} seasonOffset={playerProps.seasonOffset()} />
                </Box>
                {player.playerLeagueUnitHistory.length > 0 &&
                    <PlayerTransferTable history={player.playerLeagueUnitHistory} playerProps={playerProps} />}
                <Box component="section">
                    <Typography component="h2" variant="h6" sx={{ mb: 1.5 }}>
                        {t('player.performance_history')}
                    </Typography>
                    <Box sx={{
                        display: 'grid', gap: 2,
                        gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: 'repeat(2, minmax(0, 1fr))' },
                    }}>
                        <PlayerHistoryChart title={tsiLabel} history={player.playerCharts}
                            series={[{ label: tsiLabel, value: entry => entry.tsi }]} />
                        <PlayerHistoryChart title={salaryLabel} history={player.playerCharts}
                            series={[{ label: salaryLabel, value: entry => Math.floor(entry.salary / rate) }]} />
                        <Box sx={{ gridColumn: '1 / -1', minWidth: 0 }}>
                            <PlayerHistoryChart title={ratingLabel} history={player.playerCharts} series={[
                                { label: ratingLabel, value: entry => entry.rating === 0 ? undefined : entry.rating / 10 },
                                {
                                    label: t('table.rating_end_of_match'), color: 'primary', dash: '6 4',
                                    value: entry => entry.ratingEndOfMatch === 0 ? undefined : entry.ratingEndOfMatch / 10,
                                },
                            ]} />
                        </Box>
                    </Box>
                </Box>
            </Stack> : <></>}
        />
    </Box>
}
