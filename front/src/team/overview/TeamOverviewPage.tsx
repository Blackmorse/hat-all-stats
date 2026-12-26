import { Card } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import { PagesEnum } from '../../common/enums/PagesEnum';
import TeamsCharts from '../TeamCharts';
import type TeamLevelDataProps from '../TeamLevelDataProps';
import TeamOverviewHeader from './TeamOverviewHeader';
import TeamStrengthRadar from './TeamStrengthRadar';

export default function TeamOverviewPage({ team }: { team: TeamLevelDataProps }) {
    const { t } = useTranslation();

    return <Card className="mt-3 shadow">
        <Card.Header as="h1" className="lead mb-0">{t(PagesEnum.TEAM_OVERVIEW)}</Card.Header>
        <Card.Body className="d-flex flex-column gap-3 p-2 p-md-3">
            <TeamOverviewHeader team={team} />
            <TeamStrengthRadar team={team} />
            <TeamsCharts key={team.teamId()} props={team} />
        </Card.Body>
    </Card>;
}
