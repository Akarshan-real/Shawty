export interface DatatableUser {
  id: string;
  name: string;
  email: string;
  avatar: string;
  role: string;
  lastLogin: string;
  twoStep: boolean;
  joinedDate: string;
}

export const usersData: DatatableUser[] = [
  {
    id: "usr_1",
    name: "Aarav Mehta",
    email: "aarav.mehta@example.com",
    avatar: "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=128&auto=format&fit=crop&q=80",
    role: "Administrator",
    lastLogin: "2 hours ago",
    twoStep: true,
    joinedDate: "12 Jan 2026",
  },
  {
    id: "usr_2",
    name: "Maya Lin",
    email: "maya.lin@example.com",
    avatar: "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=128&auto=format&fit=crop&q=80",
    role: "Developer",
    lastLogin: "Yesterday",
    twoStep: true,
    joinedDate: "04 Feb 2026",
  },
  {
    id: "usr_3",
    name: "Liam O'Connor",
    email: "liam.oconnor@example.com",
    avatar: "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=128&auto=format&fit=crop&q=80",
    role: "Analyst",
    lastLogin: "3 days ago",
    twoStep: false,
    joinedDate: "19 Feb 2026",
  },
  {
    id: "usr_4",
    name: "Sofia Rossi",
    email: "sofia.rossi@example.com",
    avatar: "https://images.unsplash.com/photo-1544005313-94ddf0286df2?w=128&auto=format&fit=crop&q=80",
    role: "Support",
    lastLogin: "5 hours ago",
    twoStep: true,
    joinedDate: "08 Mar 2026",
  },
  {
    id: "usr_5",
    name: "Noah Kim",
    email: "noah.kim@example.com",
    avatar: "https://images.unsplash.com/photo-1500648767791-00dcc994a43e?w=128&auto=format&fit=crop&q=80",
    role: "Developer",
    lastLogin: "1 week ago",
    twoStep: false,
    joinedDate: "27 Mar 2026",
  },
  {
    id: "usr_6",
    name: "Elena Vance",
    email: "elena.vance@example.com",
    avatar: "https://images.unsplash.com/photo-1494790108377-be9c29b29330?w=128&auto=format&fit=crop&q=80",
    role: "Product Lead",
    lastLogin: "10 mins ago",
    twoStep: true,
    joinedDate: "14 Apr 2026",
  },
  {
    id: "usr_7",
    name: "Daniel Park",
    email: "daniel.park@example.com",
    avatar: "https://images.unsplash.com/photo-1522075469751-3a6694fb2f61?w=128&auto=format&fit=crop&q=80",
    role: "Viewer",
    lastLogin: "2 weeks ago",
    twoStep: false,
    joinedDate: "01 May 2026",
  },
];
