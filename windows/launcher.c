/* Zettelium.exe : lance le Java embarqué, sans console.
 * Pas d'archive CDS ici : sous Wine elle bloquait l'affichage, non vérifiée sur un vrai Windows. */
#include <windows.h>
#include <wchar.h>

#define LEN 32768

int WINAPI wWinMain(HINSTANCE instance, HINSTANCE previous, PWSTR args, int show) {
    static wchar_t dir[LEN], java[LEN], command[LEN];
    GetModuleFileNameW(NULL, dir, LEN);
    *wcsrchr(dir, L'\\') = 0;
    swprintf(java, LEN, L"%ls\\runtime\\bin\\javaw.exe", dir);
    swprintf(command, LEN,
             L"\"%ls\" -XX:TieredStopAtLevel=1 -Dcompose.application.configure.swing.globals=true "
             L"-cp \"%ls\\app\\*\" com.zettelium.app.MainKt %ls",
             java, dir, args);

    STARTUPINFOW startup = { sizeof(startup) };
    PROCESS_INFORMATION process;
    if (!CreateProcessW(java, command, NULL, NULL, FALSE, 0, NULL, NULL, &startup, &process)) {
        MessageBoxW(NULL, L"Impossible de lancer runtime\\bin\\javaw.exe.\nDécompressez l'archive en entier.",
                    L"Zettelium", MB_ICONERROR);
        return 1;
    }
    CloseHandle(process.hThread);
    CloseHandle(process.hProcess);
    return 0;
}
