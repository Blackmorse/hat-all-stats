import { Card, Col, Row } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import EmojiEventsOutlinedIcon from '@mui/icons-material/EmojiEventsOutlined';
import SportsSoccerIcon from '@mui/icons-material/SportsSoccer';
import StarBorderIcon from '@mui/icons-material/StarBorder';
import PlayerRecordCard from '../../common/elements/PlayerRecordCard';
import CountryImage from '../../common/elements/CountryImage';
import { PagesEnum } from '../../common/enums/PagesEnum';
import Mappings from '../../common/enums/Mappings';
import { ageFormatter } from '../../common/Formatters';
import PlayerLink from '../../common/links/PlayerLink';
import TeamLink from '../../common/links/TeamLink';
import ExecutableComponent from '../../common/sections/HookExecutableComponent';
import { getTeamHallOfFame } from '../../rest/clients/TeamStatsClient';
import type { HallOfFameEntry } from '../../rest/models/team/HallOfFame';
import ClubDreamTeam from './ClubDreamTeam';

const firstArchivedSeason = 74;

const categories = [
    { id: 'legend', Icon: EmojiEventsOutlinedIcon, color: 'text-warning' },
    { id: 'goalMachine', Icon: SportsSoccerIcon, color: 'text-success' },
    { id: 'starPerformer', Icon: StarBorderIcon, color: 'text-primary' },
] as const;

export default function TeamHistoryPage({ teamId, countries }: { teamId: number; countries: ReadonlyMap<number, string> }) {
    const { t } = useTranslation();

    return <Card className="mt-3 shadow">
        <Card.Header as="h1" className="lead mb-0">{t(PagesEnum.CLUB_HISTORY)}</Card.Header>
        <Card.Body className="p-2 p-md-3">
            <section aria-labelledby="hall-of-fame">
                <h2 id="hall-of-fame" className="h4 mb-1">{t('hall_of_fame.title')}</h2>
                <p className="text-secondary mb-3">{t('hall_of_fame.coverage', { season: firstArchivedSeason })}</p>
                <div className="position-relative rounded overflow-hidden" style={{ minHeight: 216 }}>
                    <ExecutableComponent<number, HallOfFameEntry[], HallOfFameEntry[] | undefined>
                        initialRequest={teamId}
                        executeRequest={getTeamHallOfFame}
                        responseToState={records => records}
                        content={({ currentState: records }) => {
                            if (!records) return <></>;
                            if (!records.length) return <p className="mb-0">{t('hall_of_fame.empty')}</p>;
                            return <Row xs={1} lg={2} xl={3} className="g-3">
                                {categories.map(category => {
                                    const record = records.find(entry => entry.category === category.id);
                                    return record && <Col key={category.id}>
                                        <HallOfFameCard entry={record} category={category}
                                            nationalityName={countries.get(record.player.nationality)} />
                                    </Col>;
                                })}
                            </Row>;
                        }}
                    />
                </div>
            </section>
            <ClubDreamTeam teamId={teamId} />
        </Card.Body>
    </Card>;
}

function HallOfFameCard({ entry, category, nationalityName }: {
    entry: HallOfFameEntry; category: typeof categories[number]; nationalityName?: string;
}) {
    const { t, i18n } = useTranslation();
    const { player, matchId, matchDate, position } = entry;
    const { id, Icon, color } = category;
    const active = player.status === 'Active';
    const name = [player.firstName, player.lastName].filter(Boolean).join(' ');
    const value = new Intl.NumberFormat(i18n.resolvedLanguage).format(id === 'starPerformer' ? entry.value / 10 : entry.value);
    const positionLabel = position && Mappings.roleToTranslationMap.get(position);

    return <PlayerRecordCard title={t(`hall_of_fame.${id}.title`)} icon={<Icon className={color} aria-hidden="true" />}
        description={t(`hall_of_fame.${id}.description`)}
        avatar={player.avatar}
        playerName={<>
            <CountryImage countryId={player.nationality} text={nationalityName} />
            {active ? <PlayerLink id={player.playerId} text={name} /> : name}
        </>}
        note={!active && t(player.status === 'Inactive' ? 'hall_of_fame.inactive' : 'hall_of_fame.unavailable', {
            date: player.observedOn,
        })}
        value={t(`hall_of_fame.${id}.value`, { value })}
        footerLink={matchId ? <div className="d-flex flex-column align-items-start">
            <a href={`https://www.hattrick.org/goto.ashx?path=/Club/Matches/Match.aspx?matchID=${matchId}`}
                target="_blank" rel="noreferrer">{t('hall_of_fame.view_match')}</a>
            {matchDate && <time className="small text-secondary" dateTime={matchDate}>{matchDate}</time>}
        </div> : undefined}
    >
        <dl className="small mb-0">
            {positionLabel && <>
                <dt>{t('table.position')}</dt>
                <dd className="mb-2">{t(positionLabel)}</dd>
            </>}
            <dt>{t('table.age')}</dt>
            <dd className="mb-2">{ageFormatter(player.age)}</dd>
            <dt>{t(active ? 'hall_of_fame.current_club' : 'hall_of_fame.last_club')}</dt>
            <dd className="mb-0"><TeamLink id={player.teamId} text={player.teamName} /></dd>
        </dl>
    </PlayerRecordCard>;
}
