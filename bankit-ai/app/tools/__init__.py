from app.tools.accounts import get_accounts
from app.tools.comparison import compare_periods
from app.tools.fraud import get_fraud_alerts
from app.tools.help import get_help
from app.tools.transactions import get_money_summary, search_transactions

# Everything the assistant can do. All of them only read data.
ALL_TOOLS = [
    get_accounts,
    search_transactions,
    get_money_summary,
    compare_periods,
    get_fraud_alerts,
    get_help,
]
