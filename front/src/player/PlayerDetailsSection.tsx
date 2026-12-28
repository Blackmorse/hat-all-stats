import { Box, Paper, Stack, Typography } from '@mui/material'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import PlayerAvatar from '../common/elements/PlayerAvatar'
import Mappings from '../common/enums/Mappings'
import { ageFormatter, injuryFormatter, salaryFormatter } from '../common/Formatters'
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
        ['player.speciality', playerProps.specialityTranslation(language, speciality)],
        ['player.experience', playerProps.skillLevelTranslation(language, experience)],
        ['player.form', playerProps.skillLevelTranslation(language, form)],
        ['table.injury', injuryFormatter(injuryLevel)],
        ['table.tsi', salaryFormatter(tsi)],
        ['table.salary', <>{salaryFormatter(salary, playerProps.currencyRate())} {playerProps.currency()}</>],
    ]

    return <Paper component="header" variant="outlined" sx={{ p: { xs: 2, sm: 3 }, borderRadius: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={3}>
            <PlayerAvatar parts={player.avatar} />
            <Box sx={{ flex: 1, minWidth: 0 }}>
                <Typography variant="overline" color="text.secondary">{t('player.player_details')}</Typography>
                <Typography component="h1" variant="h4" sx={{ mb: 2, overflowWrap: 'anywhere' }}>
                    {player.firstName} {player.lastName}
                </Typography>
                <Box component="dl" sx={{
                    display: 'grid',
                    gridTemplateColumns: 'repeat(auto-fit, minmax(min(100%, 8rem), 1fr))',
                    gap: 1,
                    m: 0,
                }}>
                    {characteristics.map(([label, value]) => <Box key={label} sx={{
                        bgcolor: 'action.hover', borderRadius: 1, px: 1.5, py: 1, overflowWrap: 'anywhere',
                    }}>
                        <Typography component="dt" variant="caption" color="text.secondary">{t(label)}</Typography>
                        <Typography component="dd" variant="body2" sx={{ m: 0, fontWeight: 600 }}>{value}</Typography>
                    </Box>)}
                </Box>
            </Box>
        </Stack>
    </Paper>
}

export default function PlayerDetailsSection({ playerProps }: { playerProps: PlayerLevelDataProps }) {
    const { t } = useTranslation()
    const currency = playerProps.currency()
    const rate = playerProps.currencyRate()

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
                    gridTemplateColumns: { xs: 'minmax(0, 1fr)', lg: 'minmax(0, 1fr) minmax(0, 26rem)' },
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
                        <PlayerHistoryChart title={t('table.tsi')} history={player.playerCharts} value={entry => entry.tsi} />
                        <PlayerHistoryChart title={`${t('table.salary')} (${currency})`} history={player.playerCharts}
                            value={entry => Math.floor(entry.salary / rate)} />
                        <PlayerHistoryChart title={t('table.rating')} history={player.playerCharts}
                            value={entry => entry.rating === 0 ? undefined : entry.rating / 10} />
                        <PlayerHistoryChart title={t('table.rating_end_of_match')} history={player.playerCharts}
                            value={entry => entry.ratingEndOfMatch === 0 ? undefined : entry.ratingEndOfMatch / 10} />
                    </Box>
                </Box>
            </Stack> : <></>}
        />
    </Box>
}
