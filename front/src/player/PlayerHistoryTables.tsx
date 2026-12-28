import {
    Box, Button, Paper, Stack, Table, TableBody, TableCell, TableContainer, TableFooter, TableHead, TableRow,
    Tooltip, Typography,
} from '@mui/material'
import { useId, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import CountryImage from '../common/elements/CountryImage'
import { ageFormatter, salaryFormatter } from '../common/Formatters'
import LeagueLink from '../common/links/LeagueLink'
import LeagueUnitLink from '../common/links/LeagueUnitLink'
import TeamLink from '../common/links/TeamLink'
import type PlayerDetails from '../rest/models/player/PlayerDetails'
import type PlayerLevelDataProps from './PlayerLevelDataProps'

function HistoryTable({ title, minWidth, compact = false, actions, children }: {
    title: string; minWidth?: number; compact?: boolean; actions?: ReactNode; children: ReactNode;
}) {
    const titleId = useId()

    return <Paper component="section" variant="outlined" sx={{ borderRadius: 2, minWidth: 0 }}>
        <Typography id={titleId} component="h2" variant={compact ? 'subtitle1' : 'h6'}
            sx={{ px: 2, py: compact ? 0.75 : 1.5, fontWeight: compact ? 600 : undefined }}>{title}</Typography>
        <TableContainer role="region" aria-labelledby={titleId} tabIndex={0} sx={{ borderRadius: 'inherit' }}>
            <Table aria-labelledby={titleId} sx={{
                minWidth,
                fontVariantNumeric: 'tabular-nums',
                '& .MuiTableCell-root': compact
                    ? { px: { xs: 0.25, sm: 0.5 }, py: 0.4, fontSize: '0.8125rem' }
                    : { px: 1.5, py: 1.25 },
                '& .MuiTableCell-root:first-of-type': compact ? { paddingInlineStart: { xs: 0.5, sm: 1.25 } } : undefined,
                '& .MuiTableCell-root:last-of-type': compact ? { paddingInlineEnd: { xs: 0.5, sm: 1.25 } } : undefined,
                '& .MuiTableCell-head, & .MuiTableCell-footer': {
                    bgcolor: 'action.hover', color: 'text.primary', fontWeight: 700,
                    fontSize: compact ? '0.75rem' : '0.875rem',
                },
                '& tfoot tr:last-child > *, & tbody:last-child tr:last-child > *': { borderBottom: 0 },
            }}>
                {children}
            </Table>
        </TableContainer>
        {actions}
    </Paper>
}

const seasonColumns = [
    ['table.league', 'player.league_goals'],
    ['player.cup', 'player.cup_goals'],
    ['dream_team.total', 'player.total_goals'],
    ['table.yellow_cards_abbr', 'player.yellow_cards'],
    ['table.red_cards_abbr', 'player.red_cards'],
    ['player.matches_abbr', 'menu.matches'],
    ['table.minutes_abbr', 'player.minutes'],
]
const visibleSeasonCount = 15

export function PlayerSeasonTable({ stats, seasonOffset }: {
    stats: PlayerDetails['playerSeasonStats']; seasonOffset: number;
}) {
    const { t, i18n } = useTranslation()
    const bodyId = useId()
    const [expanded, setExpanded] = useState(false)
    const number = new Intl.NumberFormat(i18n.resolvedLanguage)
    const recentSeasons = [...stats.entries].reverse()
    const entries = expanded ? recentSeasons : recentSeasons.slice(0, visibleSeasonCount)
    const actions = recentSeasons.length > visibleSeasonCount && <Box sx={{ display: 'flex', justifyContent: 'flex-end', p: 0.5 }}>
        <Button size="small" aria-expanded={expanded} aria-controls={bodyId} onClick={() => setExpanded(!expanded)}
            sx={{ textTransform: 'none' }}>{t(expanded ? 'player.show_fewer_seasons' : 'player.show_more_seasons')}</Button>
    </Box>
    return <HistoryTable title={t('player.season_stats')} compact actions={actions}>
        <colgroup><col style={{ width: '1%' }} /></colgroup>
        <colgroup span={3} />
        <colgroup span={2} />
        <colgroup span={2} />
        <TableHead>
            <TableRow>
                <TableCell scope="col" rowSpan={2}>{t('filter.season')}</TableCell>
                <TableCell scope="colgroup" colSpan={3} align="center">{t('overview.goals')}</TableCell>
                <TableCell scope="colgroup" colSpan={2} align="center">{t('player.cards')}</TableCell>
                {seasonColumns.slice(5).map(([short, full]) =>
                    <TableCell key={full} align="right" scope="col" rowSpan={2} aria-label={t(full)}>
                        <Tooltip title={t(full)}><span>{t(short)}</span></Tooltip>
                    </TableCell>)}
            </TableRow>
            <TableRow>
                {seasonColumns.slice(0, 5).map(([short, full]) => <TableCell key={full} align="right" scope="col" aria-label={t(full)}>
                    <Tooltip title={t(full)}><span>{t(short)}</span></Tooltip>
                </TableCell>)}
            </TableRow>
        </TableHead>
        <TableBody id={bodyId}>
            {stats.entries.length === 0 &&
                <TableRow><TableCell colSpan={8}>{t('player.no_history')}</TableCell></TableRow>}
            {entries.map(entry => <TableRow key={entry.season} hover>
                <TableCell component="th" scope="row" sx={{ fontWeight: 600 }}>{entry.season + seasonOffset}</TableCell>
                {[entry.leagueGoals, entry.cupGoals, entry.allGoals, entry.yellowCards, entry.redCards,
                    entry.matches, entry.playedMinutes].map((value, index) =>
                    <TableCell key={seasonColumns[index][1]} align="right">{number.format(value)}</TableCell>)}
            </TableRow>)}
        </TableBody>
        <TableFooter>
            <TableRow>
                <TableCell component="th" scope="row">{t('dream_team.total')}</TableCell>
                {[stats.totalLeagueGoals, stats.totalCupGoals, stats.totalAllGoals, stats.totalYellowCards,
                    stats.totalRedCard, stats.totalMatches, stats.totalPlayedMinutes].map((value, index) =>
                    <TableCell key={seasonColumns[index][1]} align="right">{number.format(value)}</TableCell>)}
            </TableRow>
        </TableFooter>
    </HistoryTable>
}

function TransferClub({ leagueId, country, teamId, teamName, unitId, unitName }: {
    leagueId: number; country?: string; teamId: number; teamName: string; unitId: number; unitName: string;
}) {
    return <Stack direction="row" spacing={1} useFlexGap sx={{ alignItems: 'baseline' }}>
        {leagueId > 0 && <LeagueLink id={leagueId} text={<CountryImage countryId={leagueId} text={country} />} />}
        <Box sx={{ overflowWrap: 'anywhere' }}>
            <Typography variant="body2" sx={{ fontWeight: 600 }}><TeamLink id={teamId} text={teamName} /></Typography>
            <Typography variant="caption"><LeagueUnitLink id={unitId} text={unitName} /></Typography>
        </Box>
    </Stack>
}

export function PlayerTransferTable({ history, playerProps }: {
    history: PlayerDetails['playerLeagueUnitHistory']; playerProps: PlayerLevelDataProps;
}) {
    const { t } = useTranslation()
    const countries = playerProps.countriesMap()

    return <HistoryTable title={t('player.transfer_history')} minWidth={680}>
        <TableHead>
            <TableRow>
                <TableCell scope="col">{t('player.season_round')}</TableCell>
                <TableCell scope="col">{t('player.from_club')}</TableCell>
                <TableCell scope="col">{t('player.to_club')}</TableCell>
                <TableCell align="right" scope="col">{t('table.age')}</TableCell>
                <TableCell align="right" scope="col">{t('table.tsi')}</TableCell>
                <TableCell align="right" scope="col">{t('table.salary')}</TableCell>
            </TableRow>
        </TableHead>
        <TableBody>
            {history.map((entry, index) => <TableRow key={index} hover>
                <TableCell component="th" scope="row" sx={{ whiteSpace: 'nowrap', fontWeight: 600 }}>
                    {entry.season + playerProps.seasonOffset()} · {entry.round}
                </TableCell>
                <TableCell>
                    <TransferClub leagueId={entry.fromLeagueId} country={countries.get(entry.fromLeagueId)}
                        teamId={entry.fromTeamId} teamName={entry.fromTeamName}
                        unitId={entry.fromLeagueUnitId} unitName={entry.fromLeagueUnitName} />
                </TableCell>
                <TableCell>
                    <TransferClub leagueId={entry.toLeagueId} country={countries.get(entry.toLeagueId)}
                        teamId={entry.toTeamId} teamName={entry.toTeamName}
                        unitId={entry.toLeagueUnitId} unitName={entry.toLeagueUnitName} />
                </TableCell>
                <TableCell align="right">{ageFormatter(entry.age)}</TableCell>
                <TableCell align="right">{salaryFormatter(entry.tsi)}</TableCell>
                <TableCell align="right" sx={{ whiteSpace: 'nowrap' }}>
                    {salaryFormatter(entry.salary, playerProps.currencyRate())} {playerProps.currency()}
                </TableCell>
            </TableRow>)}
        </TableBody>
    </HistoryTable>
}
