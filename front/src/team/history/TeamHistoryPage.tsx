import { Card, Col, Row } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import EmojiEventsOutlinedIcon from '@mui/icons-material/EmojiEventsOutlined';
import SportsSoccerIcon from '@mui/icons-material/SportsSoccer';
import StarBorderIcon from '@mui/icons-material/StarBorder';
import PlayerAvatar from '../../common/elements/PlayerAvatar';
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
                                        <PlayerRecordCard entry={record} category={category}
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

function PlayerRecordCard({ entry, category, nationalityName }: {
    entry: HallOfFameEntry; category: typeof categories[number]; nationalityName?: string;
}) {
    const { t, i18n } = useTranslation();
    const { player, matchId, matchDate, position } = entry;
    const { id, Icon, color } = category;
    const active = player.status === 'Active';
    const name = [player.firstName, player.lastName].filter(Boolean).join(' ');
    const value = new Intl.NumberFormat(i18n.resolvedLanguage).format(id === 'starPerformer' ? entry.value / 10 : entry.value);
    const positionLabel = position && Mappings.roleToTranslationMap.get(position);

    return <Card as="article" className="h-100 shadow-sm">
        <Card.Header className="bg-white py-3">
            <div className="d-flex align-items-center gap-2">
                <Icon className={color} aria-hidden="true" />
                <h3 className="h5 mb-0">{t(`hall_of_fame.${id}.title`)}</h3>
            </div>
            <div className="small text-secondary mt-1">{t(`hall_of_fame.${id}.description`)}</div>
        </Card.Header>
        <Card.Body className="p-3">
            <div className="d-flex flex-wrap gap-3 align-items-center">
                <PlayerAvatar parts={player.avatar} />
                <div className="flex-grow-1" style={{ flexBasis: '8rem' }}>
                    <h4 className="h6 mb-2">
                        <CountryImage countryId={player.nationality} text={nationalityName} />
                        {active ? <PlayerLink id={player.playerId} text={name} /> : name}
                    </h4>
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
                </div>
            </div>
            {!active && <p className="small text-secondary mb-0 mt-3">
                {t(player.status === 'Inactive' ? 'hall_of_fame.inactive' : 'hall_of_fame.unavailable', {
                    date: player.observedOn,
                })}
            </p>}
        </Card.Body>
        <Card.Footer className="d-flex flex-wrap align-items-center justify-content-between gap-2 py-2">
            <strong className="fs-5">{t(`hall_of_fame.${id}.value`, { value })}</strong>
            {matchId && <div className="d-flex flex-column align-items-start">
                <a href={`https://www.hattrick.org/goto.ashx?path=/Club/Matches/Match.aspx?matchID=${matchId}`}
                    target="_blank" rel="noreferrer">{t('hall_of_fame.view_match')}</a>
                {matchDate && <time className="small text-secondary" dateTime={matchDate}>{matchDate}</time>}
            </div>}
        </Card.Footer>
    </Card>;
}
