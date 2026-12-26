export interface User {
  id: string;
  email: string;
  name: string;
  role: 'FAN' | 'ADMIN';
}

export interface TeamInfo {
  id: string;
  code: string;
  name: string;
  color: string;
}

export interface Scoreboard {
  innings: number;
  battingTeam: string;
  battingCode: string;
  bowlingTeam: string;
  bowlingCode: string;
  runs: number;
  wickets: number;
  overs: string;
  legalBalls: number;
  currentOver: number;
  nextPredictableOver: number | null;
  maxOvers: number;
  runRate: number;
  extras: number;
  target: number | null;
  runsNeeded: number | null;
  ballsRemaining: number | null;
  requiredRunRate: number | null;
  partnership: { runs: number; balls: number };
  striker: string | null;
  nonStriker: string | null;
  bowler: string | null;
}

export interface BatterStats {
  name: string;
  runs: number;
  balls: number;
  fours: number;
  sixes: number;
  strikeRate: number;
  isOut: boolean;
  dismissal: string | null;
}

export interface BowlerStats {
  name: string;
  legalBalls: number;
  overs: string;
  runsConceded: number;
  wickets: number;
  economy: number;
  wides: number;
  noBalls: number;
}

export interface OverSummary {
  innings: number;
  over: number;
  runs: number;
  wickets: number;
  legalBalls: number;
  complete: boolean;
  balls: string[];
}

export interface RecentBallPulse {
  seq: number;
  overBall: string;
  label: string;
  runs: number;
  wicket: boolean;
  boundary: boolean;
  extraType: string;
}

export interface MatchPulseData {
  momentumScore: number;
  momentumLabel: 'Surging' | 'Batting Edge' | 'Balanced' | 'Bowling Pressure' | 'Wicket Storm' | string;
  recentRunRate: number;
  overallRunRate: number;
  recentRuns: number;
  recentWickets: number;
  recentBoundaries: number;
  recentBalls: RecentBallPulse[];
  overTimeline: OverSummary[];
}

export interface InningsSummaryItem {
  innings: number;
  summary: string;
  highlights: string[];
}

export interface MatchDetails {
  id: string;
  title: string;
  venue: string;
  format: string;
  maxOvers: number;
  status: string;
  currentCycle: number;
  currentInnings: number;
  lastSeq: number;
  resultText: string | null;
  teamA: TeamInfo;
  teamB: TeamInfo;
  scoreboard: Scoreboard;
  pulse: MatchPulseData;
  inningsSummaries: InningsSummaryItem[];
}

export interface InningsScorecard {
  inningsNumber: number;
  battingTeam: string;
  battingCode: string;
  totalRuns: number;
  wickets: number;
  overs: string;
  legalBalls: number;
  runRate: number;
  target: number | null;
  isCompleted: boolean;
  aiSummary: string | null;
  highlights: string[];
  batters: BatterStats[];
  bowlers: BowlerStats[];
  extras: { total: number; wides: number; noBalls: number; byes: number; legByes: number };
  currentPartnership: { runs: number; balls: number };
  oversSummary: OverSummary[];
}

export interface MatchScorecardResponse {
  matchId: string;
  title: string;
  currentCycle: number;
  currentInnings: number;
  lastSeq: number;
  innings: InningsScorecard[];
}

export interface BallEvent {
  type: 'ball';
  seq: number;
  matchId: string;
  cycleNumber: number;
  innings: number;
  over: number;
  ball: number;
  isLegal: boolean;
  runs: number;
  batsmanRuns: number;
  extras: { runs: number; type: string };
  extraRuns: number;
  extraType: string;
  wicket: boolean;
  wicketType: string | null;
  dismissedName: string | null;
  batterName: string;
  nonStrikerName: string;
  bowlerName: string;
  battingTeam: string;
  bowlingTeam: string;
  totalScore: {
    runs: number;
    wickets: number;
    overs: string;
    legalBalls: number;
    runRate: number;
  };
  teamRuns: number;
  teamWickets: number;
  teamLegalBalls: number;
  oversDisplay: string;
  runRate: number;
  commentary: string | null;
  createdAt: string;
}

export interface PredictionItem {
  id: string;
  matchId?: string;
  cycleNumber: number;
  innings: number;
  over: number;
  bucket: '0-5' | '6-10' | '11+';
  scored: boolean;
  actualRuns: number | null;
  points: number;
  createdAt: string;
}

export interface LeaderboardEntry {
  rank: number;
  userId: string;
  name: string;
  totalPoints: number;
  correctPredictions: number;
  totalPredictions: number;
  accuracy: number;
  streak: number;
  recentPoints: number[];
}

export interface ChatMessageItem {
  id: string;
  matchId: string;
  userId: string;
  userName: string;
  text: string;
  createdAt: string;
}

export interface AdminOverviewResponse {
  simulator: { running: boolean; intervalMs: number; lastTickAt: string | null };
  realtime: { connectedFans: number; demoConnectedFans: number };
  ai: { geminiConfigured: boolean };
  counts: {
    totalUsers: number;
    totalPredictions: number;
    totalChatMessages: number;
    totalBalls: number;
  };
  demoMatch: MatchDetails;
  recentEvents: Array<{
    seq: number;
    innings: number;
    overBall: string;
    batterName: string;
    bowlerName: string;
    runs: number;
    extraType: string;
    wicket: boolean;
    commentary: string | null;
    createdAt: string | null;
  }>;
}
