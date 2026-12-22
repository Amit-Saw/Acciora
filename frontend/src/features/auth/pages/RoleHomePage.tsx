import { ROLE_LABEL } from "../../auth/roles";
import type { Role } from "../../auth/types";
import { Card } from "../../../shared/components/ui";

const NEXT_WORKFLOW: Record<Role, string> = {
	CUSTOMER: "Restaurant discovery, ordering and live tracking arrive in the customer workflow task.",
	RESTAURANT: "Incoming orders and legal lifecycle actions arrive in the restaurant workflow task.",
	RIDER: "Offers, availability and delivery workflow arrive in the rider workflow task.",
	ADMIN: "Operational metrics, delays and administrative support arrive in the admin workflow task."
};

export function RoleHomePage({ role }: { role: Role }) {
	return (
		<div className="flex flex-col gap-4">
			<header>
				<h1 className="text-2xl font-semibold tracking-tight">{ROLE_LABEL[role]} overview</h1>
				<p className="text-sm text-muted">Signed in with the Acciora {ROLE_LABEL[role].toLowerCase()} role.</p>
			</header>
			<Card title="Foundation ready">
				<p className="text-sm text-muted">
					Authentication, protected routing and the shared layout are active. {NEXT_WORKFLOW[role]}
				</p>
			</Card>
		</div>
	);
}
