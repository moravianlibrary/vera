// The frame every dialog shares: the title, the body, a footer
// with Cancel and the one primary button, and a server refusal said inline above it, keeping
// what was typed. Once something is typed it closes only deliberately: Esc, the overlay, × and
// Cancel ask "Discard changes?" first. Centred where there is room,
// a full-screen sheet on a phone (decided 2026-10-06), where × in its head is the Cancel and
// an irreversible primary is outlined rather than filled.
// A stepped dialog puts its steps under the title and a Back before the primary.
// TODO(rrandiak): Back closing it on a phone.

import type { ReactNode } from "react";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import type { Refusal } from "@/hooks/use-action-mutation";
import { useTier } from "@/hooks/use-tier";
import { cn } from "@/lib/utils";

export interface DialogPrimaryAction {
  label: string;
  isDestructive?: boolean;
  isPending?: boolean;
  // Only while a required field is empty.
  isDisabled?: boolean;
  disabledReason?: string;
  // A hand-off elsewhere, opened in a new tab as a link (the Message dialog), rather than a call
  // to the server; `onSelect` runs as it opens.
  href?: string;
  onSelect: () => void;
}

export interface DialogSecondaryAction {
  label: string;
  isDestructive?: boolean;
  href?: string;
  onSelect?: () => void;
}

export interface DialogShellProps {
  isOpen: boolean;
  onClose: () => void;
  // "Delete Moravica 2026?", "Decline Národní listy".
  title: ReactNode;
  // What it acts on, shown beneath the title.
  description?: string;
  width?: "regular" | "wide";
  // While true, closing asks "Discard changes?" first.
  isDirty?: boolean;
  primary: DialogPrimaryAction;
  // Null on a result screen, where the primary is the only way on ("Done").
  cancelLabel?: string | null;
  // Apart, at the start of the footer: an editor's "Delete…".
  secondary?: DialogSecondaryAction;
  // Under the title: a stepped dialog's steps.
  head?: ReactNode;
  // Back to the step before.
  onBack?: () => void;
  refusal?: Refusal | null;
  children?: ReactNode;
}

const widthClasses = { regular: "sm:max-w-xl", wide: "sm:max-w-4xl" } as const;

export function DialogShell({
  isOpen,
  onClose,
  title,
  description,
  width = "regular",
  isDirty = false,
  primary,
  cancelLabel,
  secondary,
  head,
  onBack,
  refusal = null,
  children,
}: DialogShellProps) {
  const { t } = useTranslation("common");
  const isPhone = useTier() === "phone";
  const [isConfirmingDiscard, setIsConfirmingDiscard] = useState(false);
  const isFilled = primary.isDestructive !== true || !isPhone;

  const requestClose = () => {
    if (primary.isPending) {
      return;
    }

    if (isDirty) {
      setIsConfirmingDiscard(true);
      return;
    }

    onClose();
  };

  return (
    <>
      <Dialog open={isOpen} onOpenChange={(open) => !open && requestClose()}>
        <DialogContent
          className={cn(
            "grid-rows-[auto_minmax(0,1fr)_auto] gap-0 p-0",
            isPhone
              ? "top-0 left-0 h-dvh max-w-none translate-x-0 translate-y-0 rounded-none border-0"
              : cn("top-[8vh] max-h-[84vh] translate-y-0 rounded-xl", widthClasses[width]),
          )}
          showCloseButton={isPhone}
          {...(description === undefined ? { "aria-describedby": undefined } : {})}
        >
          <DialogHeader className="border-b px-6 py-4 text-left">
            <DialogTitle className="pr-8 leading-snug">{title}</DialogTitle>
            {description !== undefined && (
              <DialogDescription className="text-xs">{description}</DialogDescription>
            )}
            {head}
          </DialogHeader>

          <div className="min-h-0 overflow-y-auto px-6 py-5 text-sm">{children}</div>

          <div>
            {refusal !== null && (
              <p role="alert" className="px-6 pb-3 text-xs text-destructive">
                {refusal.message}
              </p>
            )}

            {/* The footer's own band runs edge to edge; the dialog has no padding of its own here. */}
            <DialogFooter className={cn("mx-0 mb-0 px-6", isPhone && "flex-col rounded-none")}>
              {secondary !== undefined && (
                <Button
                  variant="outline"
                  className={cn(
                    "sm:mr-auto",
                    secondary.isDestructive === true && "text-destructive",
                    isPhone && "order-last w-full",
                  )}
                  asChild={secondary.href !== undefined}
                  onClick={secondary.href === undefined ? secondary.onSelect : undefined}
                  disabled={secondary.href === undefined && primary.isPending}
                >
                  {secondary.href !== undefined ? (
                    <a href={secondary.href}>{secondary.label}</a>
                  ) : (
                    secondary.label
                  )}
                </Button>
              )}
              {!isPhone && cancelLabel !== null && (
                <Button variant="outline" onClick={requestClose} disabled={primary.isPending}>
                  {cancelLabel ?? t("dialog.cancel")}
                </Button>
              )}
              {onBack !== undefined && (
                <Button variant="outline" onClick={onBack} disabled={primary.isPending}>
                  {t("dialog.back")}
                </Button>
              )}
              <PrimaryButton primary={primary} isFilled={isFilled} isPhone={isPhone} />
            </DialogFooter>
          </div>
        </DialogContent>
      </Dialog>

      <AlertDialog open={isConfirmingDiscard} onOpenChange={setIsConfirmingDiscard}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>{t("dialog.discardTitle")}</AlertDialogTitle>
            <AlertDialogDescription>{t("dialog.discardDescription")}</AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel>{t("dialog.keepEditing")}</AlertDialogCancel>
            <AlertDialogAction
              variant="destructive"
              onClick={() => {
                setIsConfirmingDiscard(false);
                onClose();
              }}
            >
              {t("dialog.discard")}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  );
}

interface PrimaryButtonProps {
  primary: DialogPrimaryAction;
  isFilled: boolean;
  isPhone: boolean;
}

function PrimaryButton({ primary, isFilled, isPhone }: PrimaryButtonProps) {
  const variant = isFilled ? (primary.isDestructive ? "destructive" : "default") : "outline";
  const className = cn(!isFilled && "text-destructive", isPhone && "w-full");
  const isDisabled = primary.isDisabled === true || primary.isPending === true;

  // A link cannot be disabled, so a disabled hand-off is a plain button.
  if (primary.href !== undefined && !isDisabled) {
    return (
      <Button asChild variant={variant} className={className}>
        <a href={primary.href} target="_blank" rel="noopener noreferrer" onClick={primary.onSelect}>
          {primary.label}
        </a>
      </Button>
    );
  }

  return (
    <Button
      variant={variant}
      className={className}
      disabled={isDisabled}
      title={primary.isDisabled === true ? primary.disabledReason : undefined}
      onClick={primary.onSelect}
    >
      {primary.label}
    </Button>
  );
}
