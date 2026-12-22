import { useState } from "react";
import type { ReactNode } from "react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AuthProvider } from "../features/auth/AuthContext";
import { ThemeProvider } from "../shared/theme/ThemeContext";

export function Providers({ children }: { children: ReactNode }) {
	const [queryClient] = useState(() => new QueryClient({
		defaultOptions: { queries: { retry: false, staleTime: 30_000 } }
	}));
	return (
		<ThemeProvider>
			<QueryClientProvider client={queryClient}>
				<AuthProvider>{children}</AuthProvider>
			</QueryClientProvider>
		</ThemeProvider>
	);
}
